# 第⑦阶段：容器化联调回顾

第⑦阶段完成的是：**将原来运行在 Windows 上的三个 Java 服务，迁移到 Docker 容器，并通过 Compose 把网关、认证、数据库、消息队列和服务调用连接起来。**

业务逻辑沿用前面阶段的实现，重点变化在于运行环境、网络地址、配置注入和启动管理。

以下配置已根据当前项目文件核对；运行和测试结果依据用户反馈。

## 1. 打包三个 Spring Boot 应用

在项目根目录执行：

```powershell
mvn -DskipTests package
```

生成三个服务各自的可执行 JAR：

```text
services/
├── transfer-service/target/*.jar
├── risk-service/target/*.jar
└── notification-service/target/*.jar
```

这里需要区分三个步骤：

```mermaid
flowchart LR
    A[Java 源代码] -->|Maven 打包| B[可执行 JAR]
    B -->|docker build| C[Docker 镜像]
    C -->|Compose 创建并启动| D[运行中的容器]
```

`-DskipTests` 表示本次打包跳过测试，因此 **BUILD SUCCESS 只证明打包成功**。容器启动和功能验证在后面单独完成。

## 2. 为三个服务创建 Dockerfile

每个服务目录下都创建了相同结构的 Dockerfile：

```dockerfile
FROM eclipse-temurin:17-jre-jammy

WORKDIR /app

COPY target/*.jar app.jar

USER 10001:10001

ENTRYPOINT ["java","-jar","/app/app.jar"]
```

各行的作用：

| 配置 | 我们做了什么 |
|---|---|
| `FROM` | 使用 Java 17 JRE 运行应用 |
| `WORKDIR /app` | 设置容器中的工作目录 |
| `COPY` | 将本地已经打包的 JAR 放入镜像 |
| `USER` | 使用非 root 用户运行应用 |
| `ENTRYPOINT` | 容器启动时执行 Java 程序 |

本次采用的是**本地 Maven 打包，再将 JAR 放进运行时镜像**。Dockerfile 本身不执行 Maven。

我们也排查了一个实际错误：

```dockerfile
COPY target/*.jar app.tar
```

文件被复制成 `app.tar`，启动命令却读取 `app.jar`，因此报错：

```text
Error: Unable to access jarfile /app/app.jar
```

修正文件名后，需要**重新构建镜像，再重建容器**，仅重启旧容器不会更新镜像内容。

## 3. 创建 .dockerignore，构建三个镜像

每个服务的 `.dockerignore`：

```dockerignore
**
!Dockerfile
!target/
!target/*.jar
```

这让构建上下文主要保留 Dockerfile 和已打包的 JAR，减少无关文件传给 Docker。

随后分别构建：

```powershell
docker build -t banking-lab/transfer-service:local ./services/transfer-service
docker build -t banking-lab/risk-service:local ./services/risk-service
docker build -t banking-lab/notification-service:local ./services/notification-service
```

其中：

- `-t` 指定镜像名称和标签。
- 最后的目录指定构建上下文。
- `COPY target/*.jar` 的源路径相对于这个构建上下文。

最终得到三个 `banking-lab/*:local` 镜像。

## 4. 先启动风控容器，打通容器网络和 JWT 校验

我们先迁移依赖较少的 `risk-service`，临时将：

```text
Windows localhost:18082 → 风控容器:8082
```

用于 Postman 单独验证。

同时覆盖监听地址：

```yaml
SERVER_ADDRESS: 0.0.0.0
```

原配置监听 `127.0.0.1`，只接受容器自身回环接口的连接；改为 `0.0.0.0` 后，其他容器及端口映射进来的请求才能访问应用。

这一环节还处理了 **Keycloak 的身份地址和网络访问地址不同**的问题。

| 用途 | 地址 |
|---|---|
| JWT 中的 issuer | `http://localhost:18080/realms/banking-lab` |
| 容器获取验签公钥 | `http://keycloak:8080/realms/banking-lab/protocol/openid-connect/certs` |
| Windows 访问 Keycloak | `http://localhost:18080` |

Keycloak 设置：

```yaml
KC_HOSTNAME: http://localhost:18080
```

风控服务分别设置 `issuer-uri` 和 `jwk-set-uri`：

- `issuer-uri` 用于验证令牌来自哪个 Realm。
- `jwk-set-uri` 用于通过容器网络取得验签公钥。

**JWT 中声明的身份地址，不要求与容器实际获取公钥的网络地址相同。**

我们还验证了两类 Token 的用途：

| Token | 目标 |
|---|---|
| Alice 用户 Token | 调用转账服务 |
| transfer-service 服务 Token | 调用风控服务 |

使用 Alice Token 请求风控时遇到了 `401`。结合既有配置，Alice Token 的 audience 不包含 `risk-service`；改用 `client_credentials` 获取的服务 Token 后，调用成功。

## 5. 接入转账容器的所有依赖

将转账服务加入 Compose，通过环境变量覆盖原来的 Windows 地址：

| 依赖 | 容器中的地址 |
|---|---|
| PostgreSQL | `postgres:5432` |
| RabbitMQ | `rabbitmq:5672` |
| 风控服务 | `http://risk-service:8082` |
| Keycloak Token 端点 | `http://keycloak:8080/realms/banking-lab/protocol/openid-connect/token` |

核心规则是：

> 容器间使用 Compose 服务名和容器端口；容器中的 `localhost` 指向容器自己。

例如，Windows 使用 `localhost:15432` 访问 PostgreSQL，转账容器则使用 `postgres:5432`。

另外还做了这些配置：

- 注入转账数据库密码和 Keycloak Client Secret。
- 设置 `SPRING_PROFILES_ACTIVE=local`，启用既有 Outbox 发布器。
- 停止 Windows 上的转账实例，避免两个实例同时处理 Outbox。
- 临时映射 `18081:8081`，便于独立验证转账容器。

Compose 的 `.env` 用于提供变量值，再通过 `environment` 显式传给应用。Windows 中原先设置的应用启动参数，不会自动全部传入容器。

## 6. 验证容器间的认证与转账

通过临时端口 `18081`，验证账户查询、转账和幂等重放。

认证流程如下：

```mermaid
sequenceDiagram
    participant P as Postman
    participant T as 转账容器
    participant K as Keycloak
    participant R as 风控容器
    participant DB as PostgreSQL

    P->>T: 转账请求 + Alice Access Token
    Note over T: 校验用户 JWT<br/>检查账户归属及业务约束

    T->>K: client_credentials<br/>客户端身份与凭据
    K-->>T: 服务 Access Token
    Note over T: Spring OAuth2 客户端管理令牌<br/>已有可用令牌时可复用

    T->>R: 风控请求 + 服务 Access Token
    Note over R: 校验签名、issuer、audience<br/>要求 risk.check 权限
    R-->>T: 允许转账

    T->>DB: 事务内更新余额<br/>写入转账记录与 Outbox
    DB-->>T: 提交成功
    T-->>P: 201 Created
```

这里的关键是：**Postman 只提交 Alice Token，转账服务自行获取服务 Token；Alice Token 不会直接转发给风控。**

验证结果包括首次转账 `201`、原样重放 `200`、相同 `transferId`，余额只扣一次。

## 7. 接入通知容器

将通知服务加入 Compose，配置：

```text
MySQL：mysql:3306
RabbitMQ：rabbitmq:5672
Profile：local
```

具体做了：

- 数据库密码复用 MySQL 应用用户的密码。
- 启用 `local` Profile，使消息监听组件生效。
- 停止 Windows 通知实例，避免与容器竞争消费。
- 不映射 HTTP 端口，因为本次通知功能通过 RabbitMQ 接收事件。

随后使用全新转账事件验证：

```mermaid
flowchart LR
    T[转账容器] -->|同一数据库事务| PG[(PostgreSQL<br/>转账记录 + Outbox)]
    PG -->|发布器读取待发布事件| T
    T -->|发布并等待确认| MQ[RabbitMQ]
    MQ -->|投递事件| N[通知容器]
    N -->|按 event_id 幂等写入| MY[(MySQL<br/>notification)]
```

这一步沿用第④阶段的可靠性机制：

- Outbox 避免数据库转账已提交，但事件尚未可靠交接的问题。
- 消费端按 `event_id` 幂等写入，应对重复投递。
- 有限重试和死信配置继续保留。

本阶段验证了容器化后的通知入库，以及转账重放不会多出通知记录。

## 8. 将 Kong 上游切换到转账容器

修改 `infra/kong/kong.yaml`：

```yaml
# 原来访问 Windows 应用
url: http://host.docker.internal:8081
```

改为：

```yaml
# 通过 Compose 网络访问容器
url: http://transfer-service:8081
```

然后执行声明配置解析检查，并重启 Kong 加载配置。

之前的 JWT 插件、路由和每分钟 60 次的 IP 限流继续保留。微服务自身的 JWT 校验和业务授权也继续保留。

通过 `localhost:18000` 验证了：

- 健康检查。
- 无令牌请求被拒绝。
- Alice 查询本人账户。
- 转账、幂等重放、余额变化和通知入库。

## 9. 移除临时端口，完成入口收口

删除转账和风控服务的：

```yaml
ports:
  - "127.0.0.1:18081:8081"
```

```yaml
ports:
  - "127.0.0.1:18082:8082"
```

重建相关容器，并重启 Kong 后再次验证。

删除 `ports` 只移除了宿主机映射，容器间仍然可以通过服务名通信，无需额外增加 `expose`。

最终架构如下：

```mermaid
flowchart TB
    P[Postman / 浏览器]
    P -->|用户登录 / 获取 Token<br/>localhost:18080| K
    P -->|业务请求 + Alice JWT<br/>localhost:18000| G

    subgraph NET[Compose 默认网络]
        G[Kong<br/>路由、JWT 校验、限流]
        T[transfer-service:8081]
        R[risk-service:8082]
        N[notification-service:8083]
        K[Keycloak:8080]
        PG[(PostgreSQL:5432)]
        MQ[RabbitMQ:5672]
        MY[(MySQL:3306)]
        REDIS[(Redis:6379<br/>已部署，当前业务链路未接入)]

        G -->|转发业务请求| T
        T -->|获取服务 Token| K
        T -->|服务 JWT / 同步调用| R
        T -->|转账与 Outbox| PG
        T -->|发布事件| MQ
        MQ -->|异步消费| N
        N -->|通知入库| MY
        T -.->|获取验签公钥| K
        R -.->|获取验签公钥| K
    end
```

**风控调用始终由转账服务直接发起，不经过 Kong。** 数据库及管理组件的本地端口仍保留，供学习和管理使用。

## 10. 验证整套停止与重新启动

最后，用户确认整套 Compose 停止、重新启动后：

- 数据仍然保留。
- 服务能够恢复。
- 网关、转账、风控和通知链路正常。

持久数据保存在既有命名卷中，应用容器可以重建。这里验证的是当前持久卷下的重启恢复，没有验证删除卷后的重建或备份恢复。

还需要记住一个启动细节：

| 配置 | 保证什么 |
|---|---|
| `service_healthy` | 等待依赖的健康检查通过 |
| `service_started` | 依赖容器已启动，不保证应用已就绪 |
| `restart: unless-stopped` | 管理容器退出后的重启行为，不保证业务调用成功 |

当前部分应用没有配置健康检查，因此，容器显示 `Up` 仍需要结合日志和接口结果判断。

## 以后修改项目时，按变化类型操作

| 修改内容 | 对应操作 |
|---|---|
| Java 代码或打包进 JAR 的配置 | Maven 打包 → 构建镜像 → 重建容器 |
| Dockerfile | 构建镜像 → 重建容器 |
| Compose 环境变量、端口等 | `docker compose up -d` 应用配置 |
| 挂载的 Kong 声明配置 | 解析校验 → 重启 Kong |
| 只想重新运行当前容器 | `restart`，不会更新镜像或 Compose 环境变量 |

第⑦阶段最值得掌握的是：**镜像负责交付应用，Compose 负责连接运行环境，服务名负责内部寻址，JWT 负责调用身份，持久卷负责保留数据。** 这套职责划分会直接延续到第⑧阶段的 Kubernetes。
