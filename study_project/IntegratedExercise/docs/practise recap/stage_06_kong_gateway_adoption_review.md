第⑥阶段做的事情是：**在现有微服务前面接入 Kong，统一处理外部路由、JWT 初步验证和限流，同时保留后端认证与业务授权。**

业务代码基本没有变化，主要改动集中在：

| 文件 | 用途 |
|---|---|
| [compose.yaml](C:/Workspace/渣打银行/study_project/IntegratedExercise/infra/compose/compose.yaml) | 启动 Kong、配置端口和文件挂载 |
| [kong.yaml](C:/Workspace/渣打银行/study_project/IntegratedExercise/infra/kong/kong.yaml) | 声明 Service、Route、Consumer 和插件 |
| [keycloak-public-key.pem](C:/Workspace/渣打银行/study_project/IntegratedExercise/infra/kong/keycloak-public-key.pem) | 保存从 Keycloak 导出的签名公钥 |

下面按接入顺序回顾。

**1. 启动 Kong：选择 DB-less 模式**

我们在 Compose 中添加了 Kong：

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

每项配置的作用：

| 配置 | 我们实现了什么 |
|---|---|
| `KONG_DATABASE: off` | 不为 Kong 创建配置数据库 |
| `KONG_DECLARATIVE_CONFIG` | 启动时从指定 YAML 加载配置 |
| 文件挂载 | 让容器读取项目里的 `kong.yaml` |
| `18000:8000` | Postman 访问 Windows 的 18000，进入容器的 8000 |
| `KONG_ADMIN_LISTEN: off` | 本阶段通过文件管理配置，关闭 Admin API |
| 日志输出 | 通过 `docker compose logs` 排查请求和代理错误 |

**关键认识：** DB-less 不表示没有配置，而是配置由文件提供。

**2. 定义 Service 和 Route：告诉 Kong 请求往哪里走**

在 `kong.yaml` 中定义：

```yaml
services:
  - name: transfer-service
    url: http://host.docker.internal:8081
    connect_timeout: 1000
    read_timeout: 10000
    write_timeout: 10000
    retries: 0
```

这里的 **Kong Service 是一个上游配置对象**，不是创建或启动一个 Java 微服务。

随后定义业务路由：

```yaml
routes:
  - name: transfer-api
    paths:
      - /api/accounts
      - /api/transfers
    strip_path: false
```

| 对象或字段 | 含义 |
|---|---|
| Service | 转发到哪个后端、使用什么超时 |
| Route | 哪些外部请求匹配这个后端 |
| `host.docker.internal` | Docker 容器访问 Windows 宿主机 |
| `strip_path: false` | 保留原始业务路径 |
| `retries: 0` | 禁用网关自动重试，便于观察转账请求行为 |

例如：

```text
收到：
http://localhost:18000/api/accounts/账户ID

转发到：
http://host.docker.internal:8081/api/accounts/账户ID
```

我们还单独创建了 `transfer-health` 路由，代理 `/actuator/health`。它不挂认证和限流插件，方便检查网络链路。

**3. 先验证普通代理，不急着添加认证插件**

最初，Kong 只转发请求：

```text
Postman → Kong → transfer-service
```

我们指导验证了：

- 健康检查能否经过 Kong 返回 `200`。
- Authorization 请求头能否传到后端。
- 请求正文和 `Idempotency-Key` 能否正常传递。

这个阶段有一个重要区别：

**即使通过 Kong 收到 `401`，也不代表 Kong 做了认证。** 当时 JWT 插件尚未启用，认证仍由 transfer-service 执行。

先打通代理，再增加插件，可以避免把网络问题和认证问题混在一起。

**4. 准备公钥：让 Kong 能验证 Keycloak 签发的 JWT**

我们在 Keycloak 中找到：

```text
banking-lab → Realm settings → Keys → RS256 签名公钥
```

保存为 PEM，然后把公钥内容内嵌到 `kong.yaml`。

```text
Keycloak 保管私钥
    → 签发 JWT

Kong 保存对应公钥
    → 验证 JWT 签名
```

**我们没有把 Keycloak 私钥或客户端 Secret 交给 Kong。**

另外，单独保存的 PEM 文件只是公钥记录；当前 Kong 配置实际使用的是 `kong.yaml` 里面的公钥内容。

**5. 创建 Consumer 和 JWT Credential：建立验签配置关联**

我们添加：

```yaml
consumers:
  - username: banking-lab-issuer
    jwt_secrets:
      - key: http://localhost:18080/realms/banking-lab
        algorithm: RS256
        secret: unused-for-rs256
        rsa_public_key: |
          -----BEGIN PUBLIC KEY-----
          公钥内容
          -----END PUBLIC KEY-----
```

这几个名称容易混淆：

| 配置 | 实际作用 |
|---|---|
| Consumer | Kong 中关联凭据的对象；本练习用它承载 realm 的验签配置 |
| `jwt_secrets` | JWT 凭据列表，虽然叫 secrets，也可以配置 RSA 公钥 |
| `key` | 用于查找凭据的标识，当前与 JWT 的 `iss` 匹配 |
| `algorithm` | 期望使用的签名算法 |
| `rsa_public_key` | 真正用于 RS256 验签的公钥 |
| `secret` | 本配置中的占位值，不参与 RS256 验签 |

**Alice 和 Bob 不需要分别创建 Consumer。** 两人的 JWT 来自同一个 realm，可以使用同一份验签配置；具体用户仍通过 JWT 的 `sub` 区分。

**6. 在业务 Route 上启用 JWT 插件**

我们将插件挂在 `transfer-api` 上：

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

Kong 收到业务请求后：

```mermaid
flowchart TD
    A["请求匹配 transfer-api"] --> B["从 Authorization 读取 JWT"]
    B --> C["读取 iss，查找对应 JWT credential"]
    C --> D["取得配置中的 RS256 公钥"]
    D --> E{"签名和 exp 检查通过？"}
    E -->|否| F["Kong 返回 401"]
    E -->|是| G["继续处理请求"]
    N["我们的配置：<br/>Consumer、credential、公钥和插件参数"] -.-> C
```

当前网关检查的是：

- 根据 `iss` 找到受信任的凭据。
- JWT 签名是否正确。
- JWT 是否过期。

**当前标准 JWT 插件配置不检查 audience 或账户归属。** 这些检查继续由微服务完成。

**7. 证明认证真的发生在 Kong**

我们没有只看一次 `401`，而是做了停机对照：

| transfer-service 状态 | 请求令牌 | 结果 |
|---|---|---|
| 停止 | 无令牌、非法令牌 | `401` |
| 停止 | 有效 Alice Token | `502/503`，上游不可达 |
| 恢复运行 | 有效 Alice Token | `200` |

你报告这些结果符合预期。

其中第一项证明：**后端已经停止，仍能返回 `401`，所以拒绝发生在 Kong。**

第二项证明：有效令牌可以通过网关认证，随后才尝试访问后端。

**8. 添加限流插件**

在同一个业务 Route 的插件列表中添加：

```yaml
- name: rate-limiting
  config:
    minute: 60
    limit_by: ip
    policy: local
    hide_client_headers: false
```

我们先使用每分钟 `5` 次，便于观察；验证后调到 `60` 次，方便后续联调。

| 参数 | 当前行为 |
|---|---|
| `limit_by: ip` | 按 Kong 看到的来源 IP 计数 |
| `policy: local` | 计数保存在当前 Kong 节点内存 |
| `minute` | 每个分钟窗口的请求配额 |
| `hide_client_headers: false` | 返回限流信息，便于观察剩余额度 |

你报告验证通过：同一窗口超限返回 `429`，进入新窗口后恢复。

需要注意：

- 账户查询和转账属于同一 Route，共享该 IP 的配额。
- 不是按 Alice、Bob 各自计数。
- 不是多个 Kong 节点共享的分布式配额。
- 健康检查不受这个业务路由插件限制。

**9. 最终验证完整转账链路**

最后，我们在 JWT 和限流都启用的情况下，通过 Kong 发起转账：

- 首次请求返回 `201`。
- 相同幂等键、相同正文重放返回 `200`。
- 两次的转账 ID 相同。
- Alice 余额只减少一次。

这些结果由你报告通过，说明接入网关后，原有认证、授权和幂等行为仍然正常。

```mermaid
sequenceDiagram
    autonumber
    participant P as Postman
    participant K as Kong
    participant T as transfer-service
    participant I as Keycloak
    participant R as risk-service
    participant D as PostgreSQL

    P->>K: 转账请求：用户 JWT + 幂等键 + 正文
    Note over K: 我们配置：Route、Consumer、JWT 和限流插件
    K->>K: 路由匹配、JWT 检查、IP 限流
    K->>T: 转发原用户 JWT、幂等键和正文

    Note over T: 原有代码：验证用户 JWT 和 audience<br/>从 sub 取得用户身份
    opt 需要新的服务令牌
        T->>I: Client Credentials 申请
        I-->>T: 服务 JWT
    end

    T->>R: 内部直连，携带服务 JWT
    Note over R: 验证服务 JWT、risk.check 权限及风控规则
    R-->>T: 风控允许

    T->>D: 事务内检查账户归属、幂等和余额<br/>更新余额、保存转账和 Outbox
    D-->>T: 提交成功
    T-->>K: 首次 201 / 幂等重放 200
    K-->>P: 返回响应
```

这张图表示成功请求主路径，省略了提前返回的幂等分支。**Kong 没有参与服务令牌申请，也没有介入内部风控调用。**

**本阶段明确的职责边界**

| 组件 | 负责什么 |
|---|---|
| Keycloak | 用户登录、客户端认证、签发 JWT |
| Kong | 外部路由、JWT 初步验证、IP 限流 |
| transfer-service | 用户 JWT 与 audience 验证、账户归属、幂等、资金事务 |
| risk-service | 服务 JWT、风控调用权限、风控业务规则 |

当前还有三个实际边界：Windows 的 `8081` 仍可以直连，因此尚未强制所有流量经过网关；Kong 公钥需要手动维护，不能自动跟随 Keycloak 密钥轮换；限流仍是单节点 IP 计数。

第⑥阶段的核心收获是：**把入口治理集中到 Kong，同时让业务服务继续对自己的身份验证、权限和数据负责。**
