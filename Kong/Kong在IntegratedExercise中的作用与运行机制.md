# Kong 在 IntegratedExercise 中的作用与运行机制

本文基于 IntegratedExercise 项目的 Kong 声明配置、Docker Compose 配置、服务认证代码及学习计划整理。描述的是当前文件中的配置；本次未启动服务或验证运行状态。Kubernetes 迁移仍在进行中，下文具体端口和服务地址对应 Compose 配置。

## 1. Kong 在这个项目中负责什么？

这是一个银行转账练习。**Kong 负责统一外部入口、初步验证 JWT、按来源 IP 限流，再把请求转发给转账服务。**

可以把它理解为银行入口检查处：Kong 检查请求，转账服务办理业务，风控服务进行内部审核。

```mermaid
flowchart TD
    P["Postman / 客户端"] -->|"① 获取用户 Token"| KC["Keycloak：身份认证、签发 JWT"]
    P -->|"② 请求 + Bearer Token：localhost:18000"| K["Kong：路由、JWT 验签、限流"]
    K -->|"③ 转发原始路径与 Token"| T["transfer-service:8081：账户查询、转账、业务授权"]
    T -->|"内部 HTTP 调用：使用服务自己的 Token"| R["risk-service:8082：风控检查"]
    T --> DB[("PostgreSQL：账户、转账、Outbox")]
    DB --> O["Outbox 发布任务"]
    O --> MQ["RabbitMQ"]
    MQ --> N["notification-service：处理通知"]
    N --> MY[("MySQL")]
```

只有外部账户和转账请求经过 Kong。**内部风控调用和异步消息不经过 Kong。**

| 工作 | 负责组件 |
| --- | --- |
| 签发用户与服务 Token | Keycloak |
| 匹配外部请求、转发到后端 | Kong |
| JWT 初步验证、IP 限流 | Kong 插件 |
| 后端 JWT 验证、账户归属与转账授权 | transfer-service |
| 风控检查 | risk-service |
| 幂等、防止重复扣款、数据库事务 | transfer-service 与 PostgreSQL |
| 异步通知 | Outbox、RabbitMQ、notification-service |

## 2. Kong 怎么知道把请求交给谁？

配置文件：`IntegratedExercise/infra/kong/kong.yaml`。

### Gateway Service：后端在哪里？

```yaml
services:
  - name: transfer-service
    url: http://transfer-service:8081
```

这里的 Gateway Service 是 Kong 中的配置对象，告诉 Kong 后端地址。它不会创建或启动 Java 应用；真正的应用由 Compose 启动。

### Route：哪些请求交给它？

```yaml
routes:
  - name: transfer-api
    paths:
      - /api/accounts
      - /api/transfers
    strip_path: false
```

例如，查询账户时：

```text
客户端访问：
http://localhost:18000/api/accounts/账户ID

Kong 转发到：
http://transfer-service:8081/api/accounts/账户ID
```

`strip_path: false` 表示保留原始路径，不删除 `/api/accounts` 前缀。

另有一条 `transfer-health` Route，匹配 `GET /actuator/health`。它没有挂业务 Route 上的 JWT 和限流插件。

## 3. JWT 是怎么工作的？

本项目使用 **Keycloak JWT**，不是 API Key。

```mermaid
sequenceDiagram
    participant P as Postman
    participant KC as Keycloak
    participant K as Kong
    participant T as 转账服务
    P->>KC: 提交登录凭据
    KC-->>P: 签发用户 JWT
    P->>K: 业务请求 + Bearer JWT
    Note over K: 按 iss 查找配置的凭据<br/>使用公钥验证签名<br/>检查 exp 是否过期
    K->>T: 转发请求和用户 JWT
    Note over T: 再次验证 JWT、检查 audience<br/>检查账户归属及业务权限
    T-->>K: 业务响应
    K-->>P: 返回结果
```

可以记成三句话：

1. **Keycloak 发证件**：使用私钥签发 JWT。
2. **Kong 检查证件**：使用配置中的公钥验证签名和过期时间。
3. **转账服务检查业务权限**：例如 Alice 是否有权操作这个账户。

### 本项目的配置要点

| 配置 | 含义 |
| --- | --- |
| Consumer：`banking-lab-issuer` | 用来承载签发方的 JWT 凭据配置 |
| Credential key | `http://localhost:18080/realms/banking-lab` |
| `algorithm: RS256` | 使用 RSA 公钥验签 |
| `key_claim_name: iss` | 用 JWT 的签发方字段查找对应凭据 |
| `claims_to_verify: [exp]` | 检查过期时间 |
| `header_names: [authorization]` | 从 Authorization 请求头读取 Token |
| 空的 query/cookie Token 名称列表 | 不从这些位置获取 Token |

这里不是为 Alice、Bob 各建一个 Kong Consumer；它们的用户身份在 JWT 中，后端根据身份进行授权。

### 为什么后端还要验证？

Kong 初步验签通过，不代表请求可以操作任何账户。后端仍须检查 Token 的 audience，以及账户归属、转账权限等业务约束。

当前 Kong 使用内嵌在 YAML 中的公钥，不会自动从 Keycloak 获取新公钥。Keycloak 轮换签名密钥后，需要同步维护 Kong 配置。独立的 PEM 文件是公钥记录，当前实际验签使用 YAML 中内嵌的内容。

## 4. 限流限制的是什么？

业务 Route 上的配置为：

```yaml
- name: rate-limiting
  config:
    minute: 60
    limit_by: ip
    policy: local
    hide_client_headers: false
```

意思是：**按 Kong 看到的来源 IP，每分钟限制 60 次，计数保存在当前 Kong 节点本地。**

- 同一 IP 对账户和转账接口的访问共享该 Route 的额度。
- 不是每个登录用户各有 60 次。
- 多个 Kong 实例不会自动共享这份本地计数。
- 超过限额时，Kong 返回 `429`，请求不会继续进入转账服务。

认证和限流都通过插件实现；实际插件执行顺序取决于插件优先级等机制，不应按 YAML 中的排列顺序推断。

## 5. Kong 的运行机制

Compose 文件：`IntegratedExercise/infra/compose/compose.yaml`。

关键配置：

```yaml
image: kong:3.9.1-ubuntu
environment:
  KONG_DATABASE: "off"
  KONG_DECLARATIVE_CONFIG: /kong/declarative/kong.yaml
  KONG_PROXY_LISTEN: "0.0.0.0:8000"
  KONG_ADMIN_LISTEN: "off"
ports:
  - "127.0.0.1:18000:8000"
volumes:
  - ../kong/kong.yaml:/kong/declarative/kong.yaml:ro
```

### 启动时

```mermaid
flowchart TD
    A["启动 Kong 容器"] --> B["读取挂载的 kong.yaml"]
    B --> C["加载 Service、Route、Consumer 和插件配置"]
    C --> D["监听容器 8000 端口"]
    D --> E["通过本机 localhost:18000 接收请求"]
```

这是 **DB-less 模式**：不需要 Kong 配置数据库，使用声明文件管理配置。Kong 不会在每次请求时重新读取 YAML。

当前 Admin API 关闭。仅保存宿主机 YAML 不会自动更新已经加载的配置；本练习通过重启 Kong 重新加载。

### 收到请求时

```text
收到请求
    ↓
匹配 Route，确定 Gateway Service
    ↓
执行适用插件，如 JWT、限流
    ↓
通过网络连接 transfer-service:8081
    ↓
转发请求，等待后端响应
    ↓
执行适用的响应阶段处理
    ↓
把响应返回客户端
```

核心机制是**反向代理**：客户端连接 Kong，Kong 再连接后端。它通过 HTTP 转发请求，而不是直接调用 Java 方法。

上游连接还配置了：

| 配置 | 当前值 | 含义 |
| --- | --- | --- |
| `connect_timeout` | 1000 毫秒 | 建立上游连接的超时 |
| `read_timeout` | 10000 毫秒 | 上游读取超时，不应简单理解为整个业务的总时长限制 |
| `write_timeout` | 10000 毫秒 | 上游写入超时 |
| `retries` | 0 | 不自动重试上游请求 |

`retries: 0` 不等于实现了防重复扣款。客户端仍可能重发请求，真正的保障来自转账服务的幂等逻辑和数据库事务。

## 6. 如何判断请求在哪一层失败？

| 现象 | 排查方向 |
| --- | --- |
| 没有 Token 或签名无效 | Kong JWT 插件可能提前拒绝 |
| 请求过多，返回 429 | Kong 限流插件 |
| 网关通过，但 Token audience 不合适 | 后端 JWT 验证 |
| 用户访问别人的账户 | 后端业务授权 |
| 后端停止，出现 502/503 等 | Kong 到后端的连接或后端可用性，结合日志确认 |
| 请求的路径没有对应 Route | Kong 路由匹配 |

不能只凭一个 `401` 就认定是 Kong 拒绝：后端也可能返回 `401`。应结合网关和应用日志判断。

练习中曾用一个对照验证网关认证：停止转账服务后，无效 Token 仍得到 `401`，有效 Token 则因为后端不可达出现上游错误。这可以证明无效 Token 的拦截发生在网关。学习计划将这些结果记录为用户报告通过，并非本次重新验证。

## 7. 面试时怎么说？

> 我的银行转账练习使用 Kong 作为外部统一入口。它根据路径把账户和转账请求转发给 transfer-service，并通过 JWT 插件初步验签、通过限流插件控制来源 IP 的请求频率。后端继续检查 Token 和账户权限，并处理风控、幂等和事务。内部风控调用及 RabbitMQ 消息链路不经过 Kong。

最容易记的一句话：**Kong 管入口和请求策略，服务管业务和数据正确性。**

## 8. kong.yaml 关键配置逐项解释

实际文件位于 [IntegratedExercise/infra/kong/kong.yaml](../study_project/IntegratedExercise/infra/kong/kong.yaml)。下面按文件顺序解释；公钥用省略说明代替，示意片段不要直接覆盖运行配置。

### 8.1 先看配置的层级

```text
_format_version                 声明文件使用什么格式
consumers                       身份与凭据对象
└─ banking-lab-issuer
   └─ jwt_secrets               信任哪个签发方、用什么公钥验签
services                        后端连接配置
└─ transfer-service
   ├─ url / timeouts / retries  后端在哪里、连接如何处理
   └─ routes                   什么请求进入这个后端
      ├─ transfer-api
      │  └─ plugins            只作用于这条业务 Route
      │     ├─ jwt
      │     └─ rate-limiting
      └─ transfer-health       单独的健康检查 Route
```

**缩进代表归属。** 例如两个插件写在 `transfer-api` 下面，因此不会因为另一条 Route 也连接同一个 Service，就自动应用到 `transfer-health`。

### 8.2 文件格式与 Consumer

```yaml
_format_version: "3.0"

consumers:
  - username: banking-lab-issuer
    jwt_secrets:
      - key: http://localhost:18080/realms/banking-lab
        algorithm: RS256
        secret: unused-for-rs256
        rsa_public_key: |
          # 此处省略实际 PEM 公钥
```

| 字段 | 通俗解释 | 本项目中要注意什么 |
| --- | --- | --- |
| `_format_version: "3.0"` | 声明配置的格式版本 | 不是 Kong 镜像版本；当前 Compose 镜像是 `3.9.1-ubuntu` |
| `consumers` | 保存 Consumer 对象的列表 | 定义对象本身不会自动启用认证，还要挂载 JWT 插件 |
| `username` | Consumer 的标识名称 | `banking-lab-issuer` 是配置名称，不是 Alice 的登录名 |
| `jwt_secrets` | 该 Consumer 关联的 JWT 凭据列表 | 名称含 secret，但里面也包含 RSA 公钥等配置 |
| `key` | 查找这份 JWT 凭据的标识 | 配合 `key_claim_name: iss`，要求 Token 的 `iss` 与它匹配 |
| `algorithm: RS256` | 使用 RSA 签名、SHA-256 的算法 | Keycloak 用私钥签名，Kong 用公钥验签 |
| `secret: unused-for-rs256` | 当前 RSA 凭据中的占位值 | RS256 验签使用 `rsa_public_key`；它不是 Keycloak Client Secret，也不是私钥 |
| `rsa_public_key` | 用来检查签名的公钥 | 必须与 Keycloak 实际签发 Token 的私钥配对 |
| 公钥后的 `\|` | YAML 的多行文本写法 | 保留 PEM 的换行，包括 BEGIN/END 行 |

这里的 `key` 虽然看起来是一个 URL，但在凭据匹配中是标识字符串。**Kong 不会因为写了这个 URL，就在每个请求时去 Keycloak 查询身份。** 本配置使用本地保存的公钥验签。

### 8.3 Service：后端地址、超时和重试

```yaml
services:
  - name: transfer-service
    url: http://transfer-service:8081
    connect_timeout: 1000
    read_timeout: 10000
    write_timeout: 10000
    retries: 0
```

| 字段 | 含义 | 直观例子 |
| --- | --- | --- |
| `name` | Kong 内部给 Service 起的名字 | 便于识别和管理配置 |
| `url` | 后端协议、主机、端口，也可包含基础路径 | 当前通过 HTTP 访问 `transfer-service:8081` |
| `connect_timeout` | 建立上游连接允许等待的时间，单位毫秒 | 不能无限等待连接建立 |
| `read_timeout` | 连续两次上游读取操作之间的超时，单位毫秒 | 后端持续不传回数据时可能触发；不是整个转账的总时长预算 |
| `write_timeout` | 连续两次向上游写入操作之间的超时，单位毫秒 | 向后端发送请求时长期写不动，可能触发 |
| `retries` | 上游代理失败时允许的重试次数 | `0` 表示不自动重试 |

`name: transfer-service` 与 URL 主机名相同，是本项目的命名选择；真正决定连接目标的是 URL。Compose 网络内的 DNS 让 Kong 能解析这个主机名，客户端不需要能解析它。

**不要把这个地址改成 `localhost:8081` 来表示另一个容器。** 在 Kong 容器里，`localhost` 指 Kong 容器自己。

### 8.4 业务 Route：匹配路径，保留路径

```yaml
routes:
  - name: transfer-api
    paths:
      - /api/accounts
      - /api/transfers
    strip_path: false
```

- `name`：Route 的管理名称，不是 URL 中必须出现的内容。
- `paths`：匹配路径列表，这里的普通路径用于前缀匹配，不只匹配一个固定账户 URL。
- 列表中的两个路径是“任意一个符合即可”，不是一个请求同时符合两个。
- `strip_path: false`：转发时保留匹配的路径前缀。
- 此业务 Route 未指定 `methods`，因此不通过 HTTP 方法限制匹配；具体接口允许 GET 还是 POST，仍由后端控制。

```text
GET /api/accounts/123  → 匹配 transfer-api → 后端收到 /api/accounts/123
POST /api/transfers   → 匹配 transfer-api → 后端收到 /api/transfers
GET /unknown         → 不匹配这里的两条 Route
```

若把 `strip_path` 改为 `true`，匹配前缀可能被去除，后端收到的路径就可能不再符合 Controller 映射。

### 8.5 JWT 插件：从哪里取 Token，如何选择公钥

```yaml
plugins:
  - name: jwt
    config:
      key_claim_name: iss
      claims_to_verify:
        - exp
      header_names:
        - authorization
      uri_param_names: []
      cookie_names: []
```

| 字段 | 含义 | 本项目的效果 |
| --- | --- | --- |
| `name: jwt` | 启用 JWT 插件 | 匹配该业务 Route 的请求进入 JWT 检查 |
| `config` | 插件参数 | 与 JWT credential 的配置分工不同 |
| `key_claim_name: iss` | 用哪个 JWT claim 查找 credential 的 `key` | 用签发方标识找到对应公钥 |
| `claims_to_verify: [exp]` | 要额外检查的时间类 claim | 检查 Token 是否过期；不等于只检查 exp 而不验签 |
| `header_names` | 从哪些请求头读取 Token | 接受 `Authorization: Bearer <token>`；HTTP 头名称不区分大小写 |
| `uri_param_names: []` | 不配置 URL 查询参数中的 Token 名称 | 不使用 `?jwt=...` 这种方式传 Token |
| `cookie_names: []` | 不配置 Cookie 中的 Token 名称 | 不从 Cookie 获取 Token |

假设用户 JWT 的 payload 包含：

```json
{
  "iss": "http://localhost:18080/realms/banking-lab",
  "sub": "alice-user-id",
  "exp": 2000000000
}
```

Kong 读取 `iss`，找到 `jwt_secrets.key` 对应的凭据，再用那份公钥验签并检查过期时间。仅仅手写同样的 `iss` 不会通过认证，因为攻击者无法生成匹配公钥的有效签名。这里的 JSON 只是字段示意，不能单独当成可用 JWT。

### 8.6 限流插件：额度、计数依据、存储位置

```yaml
- name: rate-limiting
  config:
    minute: 60
    limit_by: ip
    policy: local
    hide_client_headers: false
```

| 字段 | 含义 | 容易误解的地方 |
| --- | --- | --- |
| `minute: 60` | 每分钟窗口允许 60 次请求 | 不是每秒 60 次，也不是最多 60 个并发连接 |
| `limit_by: ip` | 按 Kong 识别的来源 IP 区分计数 | 同一出口 IP 下的 Alice、Bob 可能共享额度，不按 JWT 的 sub 分开 |
| `policy: local` | 在当前 Kong 节点内存中计数 | 本项目 Redis 的存在不会让这个插件自动使用 Redis |
| `hide_client_headers: false` | 保留返回给客户端的限流提示头 | 可通过额度和剩余额度等响应头观察限流情况 |

在符合其他检查的情况下，同一个 IP 在同一窗口内访问账户接口 40 次、转账接口 20 次，就已经用完这条业务 Route 的 60 次额度。

### 8.7 健康检查 Route：为什么单独放？

```yaml
- name: transfer-health
  paths:
    - /actuator/health
  methods:
    - GET
  strip_path: false
```

`methods: [GET]` 表示只有 GET 请求符合这条 Route 的方法条件。该路径也是普通前缀匹配，不是严格精确匹配声明。

它与 `transfer-api` 是并列 Route，没有挂 JWT 和限流插件，因此可以用来观察代理到后端的健康接口是否可达。后端也将这个健康路径配置为允许匿名访问。

**声明一个 health Route 不等于配置了 Kong 主动健康检查。** 当前是客户端请求健康接口、Kong 代为转发；也不等于 Kong 会自动检查所有依赖并切换到备用实例。

### 8.8 用一条完整请求串起配置

```http
POST http://localhost:18000/api/transfers
Authorization: Bearer <Alice的JWT>
Idempotency-Key: <本次转账的幂等键>
Content-Type: application/json
```

1. Compose 把本机 `18000` 的流量送到 Kong 容器 `8000`。
2. `/api/transfers` 匹配 `transfer-api`，确定后端 Service。
3. 适用的 JWT、限流插件执行检查；顺序不由 YAML 排列决定。
4. 检查通过后，按 `url` 连接 `transfer-service:8081`。
5. 因为 `strip_path: false`，后端仍收到 `/api/transfers`。
6. JWT、幂等键和请求数据供后端验证和处理；Kong 不负责实现转账幂等。
7. 后端完成授权、风控、事务等业务处理，将响应经 Kong 返回。

这段请求省略了业务 JSON，是请求头和路径示意，不是可以直接执行的完整转账请求。

字段说明参考：[Kong JWT 插件](https://developer.konghq.com/plugins/jwt/)、[Kong Rate Limiting 插件](https://developer.konghq.com/plugins/rate-limiting/)。项目具体取值以当前 YAML 和固定镜像版本为准。

## 项目依据

- [Kong 配置](../study_project/IntegratedExercise/infra/kong/kong.yaml)
- [Compose 配置](../study_project/IntegratedExercise/infra/compose/compose.yaml)
- [学习任务计划](../study_project/IntegratedExercise/docs/learning-plan.md)
- [第六阶段 Kong 接入回顾](../study_project/IntegratedExercise/docs/practise%20recap/stage_06_kong_gateway_adoption_review.md)

Mermaid 图需要支持 Mermaid 的 Markdown 阅读器才能渲染；不支持时仍可查看图形源码。
