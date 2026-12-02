# 银行微服务综合练习：项目设计

日期：2026-12-02。状态：待用户审阅；这是设计文档，尚未创建应用代码或安装依赖。

## 1. 目标与已确认选择

目标是让学习者跟随一笔行内转账，实际理解网关、JWT、服务身份、同步 HTTP、数据库事务、缓存、可靠异步消息与 Kubernetes 部署。

用户已确认：Windows IDE + Windows Java 17/Maven 开发，Docker Desktop 运行 Linux 容器；随后部署到本地 Kubernetes。业务范围采用转账、风控、通知三个服务，身份提供方为 Keycloak，网关为 Kong。

本文件中的具体接口、错误码、测试数据和目录是设计建议，由实现者按本设计落实；不是用户已经逐项指定的要求。

### 开发方式的比较

1. **已选：Windows 开发 + Docker Desktop。** 复用当前 JDK 和 Maven，IDE 断点调试方便；须处理容器访问宿主机和令牌地址差异。
2. WSL 内开发 + Docker Desktop 集成。构建和运行环境更接近 Linux，但需配置 WSL JDK、IDE 远程开发及源码位置；本次不采用。

源码保留在当前工作目录，不迁移、不建立第二份副本。不在 Ubuntu 另起 Docker Engine。

2026-12-02 检查结果：目录为空；Windows PATH 中存在 Java 17、Maven、Git、kubectl；Docker CLI 存在但连接不上 desktop-linux 引擎。未确认 Ubuntu 状态、机器内存或 Kubernetes 就绪状态。下一阶段先检查环境，不能把安装了 CLI 等同于环境可用。

## 2. 范围与边界

实现：CNY 行内转账、两位预置用户及账户、本人账户查询、单笔限额及收款账户黑名单、发送者站内通知、认证与权限、重复请求和重复事件处理、启动与排错说明。

第一版不实现：真实资金接入、跨行支付、完整银行账务/总账、短信供应商、前端页面、人工审批、累计限额、分布式事务、生产高可用、Service Mesh、多地域容灾。三个应用各单副本，避免把 Outbox 多发布器协调混入第一版。

这是一套教学用余额转账模型。transfer_record 保存成功转账，不宣称它等价于完整复式记账系统。保留原始记录，不提供删除或改写成功转账的业务 API。

## 3. 技术与仓库

- Java 17；Maven 多模块及 Wrapper；Spring Boot 的 Java 17 兼容稳定版本。实现计划阶段核对并锁定具体补丁版本，统一 BOM，不使用动态版本。
- Spring MVC、RestClient、Spring Security Resource Server / OAuth2 Client、Spring JDBC、Flyway、Spring Data Redis、Spring AMQP、Actuator。
- PostgreSQL：transfer_db、keycloak_db，独立数据库和权限账户；MySQL：notification_db。
- Redis、RabbitMQ、Keycloak、Kong 开源 Gateway + JWT 插件。Compose 阶段 Kong 使用 DB-less 声明配置；Kubernetes 阶段由 KIC 管理。
- 基础设施镜像、Chart 和 Maven 依赖在实现阶段验证兼容性后固定版本，不使用 latest。Kong 官方 OIDC 企业插件不作为依赖。
- SQL 和契约不依赖共享业务模块；数据库只由所属服务访问。

```text
IntegratedExercise/
  pom.xml
  mvnw / mvnw.cmd / .mvn/
  services/
    transfer-service/
    risk-service/
    notification-service/
  infra/
    compose/
    keycloak/
    kong/
    k8s/
  scripts/                 # Windows 主入口，必要时附 WSL 辅助命令
  requests/                # 可直接执行的 API 请求示例
  docs/                    # 架构、操作手册和实现计划
```

每个服务有自己的 pom.xml、Dockerfile、配置、测试和数据库迁移（风控无数据库）。README 标明命令所在目录、使用 PowerShell 还是 Bash、预期输出与失败处理。仓库统一 UTF-8 和 LF；Windows Maven 入口使用 mvnw.cmd。密码通过未提交的本地配置或 Secret 注入，示例文件只给占位值。

## 4. 组件与通信

```mermaid
flowchart TB
  U[浏览器 / Postman] -->|登录| K[Keycloak]
  U -->|用户 JWT| G[Kong Gateway]
  G -->|账户及转账 API| T[转账服务]
  G -->|通知查询 API| N[通知服务]
  T -->|服务 JWT，同步 HTTP| R[风控服务]
  T --> P[(PostgreSQL)]
  T --> C[(Redis)]
  T -->|Outbox 发布| Q[RabbitMQ]
  Q -->|异步投递| N
  N --> M[(MySQL)]
  T -->|Client Credentials| K
```

箭头表示请求、数据访问或消息投递。图省略认证库与配置控制链路；KIC 同步 Kubernetes 资源到 Kong，不在业务请求数据路径中。内部 HTTP 和 RabbitMQ 流量不经过外部 Kong。

### 三种运行模式

| 模式 | 应用位置 | 基础设施位置 | 风控地址 |
|---|---|---|---|
| local | Windows IDE，8081/8082/8083 | Docker Desktop | http://localhost:8082 |
| compose | Docker Desktop 容器，内部均 8080 | 同一 Compose 项目 | http://risk-service:8080 |
| k8s | Docker Desktop 本地 Kubernetes | 同一学习 Namespace | http://risk-service:8080 |

所有地址由配置注入，不硬编码在业务类中。Docker Desktop 作为唯一引擎；Kubernetes 阶段只启用一个本地集群，并明确镜像推送/加载方式，不假设 Docker 构建的镜像自动对任意集群可见。

local 模式下 Kong 上游使用 host.docker.internal:8081、8083。compose 使用容器服务名。k8s 使用 HTTPRoute、Kubernetes Service 和 KIC。风控没有外部 Kong Route。

## 5. API 契约与规则

所有金额使用 BigDecimal 与数据库 DECIMAL(18,2)，HTTP 金额字段为十进制字符串，不使用浮点类型。仅支持 CNY；输入金额必须大于零、最多两位小数、符合数据库范围；同账户转账返回 400。

| 服务 | 接口 | 说明 |
|---|---|---|
| transfer | GET /api/accounts/{id} | 本人账户基本信息，不含余额；使用缓存 |
| transfer | GET /api/accounts/{id}/balance | 本人账户余额，读 PostgreSQL |
| transfer | POST /api/transfers | 创建转账，必传 Idempotency-Key |
| transfer | GET /api/transfers/{id} | 仅转出方可查询成功转账 |
| risk | POST /internal/risk/check | 仅允许转账服务身份调用 |
| notification | GET /api/notifications | 当前用户的通知，分页，按 createdAt/id 倒序 |

账户和转账主键使用 UUID；幂等键为 1–64 个 ASCII 字母、数字、连字符或下划线。POST /api/transfers 的业务字段是 fromAccountId、toAccountId、amount、currency。请求身份由 JWT sub 推导，不接受客户端指定操作者身份。

转账成功返回 201 和 transferId、SUCCESS、金额、币种、时间；相同用户与幂等键且参数相同的成功重放返回 200 和原记录；同键参数不同返回 409。金额归一化到两位后比较，请求指纹包括两个账户、金额、币种。

统一错误体包含 code、message、requestId。400 参数错误；401 无效或缺失令牌；403 权限不足；404 记录不存在；409 成功幂等记录的参数冲突；422 余额不足、账户不可用或风控拒绝；503 风控超时/不可用。非本人记录返回 403，不返回记录内容。

风控请求含 transferId、fromAccountId、toAccountId、amount、currency，返回 decision=ALLOW/REJECT 和稳定 reasonCode。HTTP 200 可以表示规则拒绝，不与网络/认证错误混淆。规则为单笔 amount <= 5000.00 CNY 且收款账户不在配置黑名单。5000.00 允许，5000.01 拒绝。该接口无资金副作用、不实现累计限额。

## 6. 转账事务与幂等

1. 验证用户令牌和参数，查询转出账户归属，并按 (initiator_sub, idempotency_key) 查找已成功记录。已存在则比较请求指纹并直接返回或报冲突，不再次风控或扣款。
2. 无成功记录时生成本次 transferId，同步风控。连接超时 1 秒、读取超时 2 秒，第一版不自动重试。超时、错误响应、非法响应均返回 503；拒绝返回 422，不进入记账事务。
3. 风控通过后开启数据库本地事务：先插入成功转账记录取得唯一键竞争权；以账户 UUID 的稳定顺序锁定两条账户行；再次验证归属、状态和余额；扣款、入账、写 Outbox，同事务提交。
4. 若失败，包含转账记录的整个事务回滚。并发相同幂等键导致唯一键冲突时，在失败事务之外读取获胜记录并比较请求指纹，返回原结果或 409。
5. 余额不足检查和更新在数据库锁保护下执行，并有非负余额约束；不依赖 Redis 锁保证资金正确。

第一版幂等保证针对成功转账：拒绝或基础设施失败不保留成功记录，允许用户重试。相同请求并发时可能重复执行无副作用的风控检查，但不能重复记账。响应丢失后重试返回原成功结果。

数据库包含 account(id, owner_sub, display_name, status, currency, balance)、transfer_record、outbox_event。迁移创建字段、外键与约束。账户基本信息缓存不包含余额或授权依据；先按数据库验证归属，再取缓存。TTL 60 秒；Redis 故障降级查询数据库，不阻止转账。

## 7. Outbox 与通知

- eventId 与 transferId 使用 UUID。TransferCompletedV1 包含 eventId、eventType、version=1、transferId、initiatorSub、fromAccountId、toAccountId、amount、currency、occurredAt。JSON 金额为字符串，时间为 UTC ISO-8601。不在事件中放 JWT、密码或完整敏感身份信息。
- Outbox 行保存事件及发送状态。事务提交后，转账服务内单线程 fixed-delay 任务每秒扫描有限批次；只有 broker 发布确认且未发生不可路由返回时标记已发送。失败保留待发送。数据库提交后即使 MQ 停止，转账仍可成功。
- 使用持久 exchange/queue、持久消息、publisher confirms 和 mandatory returns。单节点开发 Broker 不宣称高可用。队列类型在 Compose 与 Kubernetes 保持一致，选用单节点也可运行的 quorum queue。
- 通知只发送给转出用户。notification 表对 event_id 加唯一约束，事务提交后手动 ACK；重复事件不新增通知并 ACK。
- 瞬时消费失败最多 3 次本地重试，间隔 1 秒；仍失败及无法解析的消息拒绝且不重新入原队列，进入死信队列。死信有查看和手动重放说明，不实现无限 requeue。
- 消费者失败或重启可能收到重复消息；以数据库唯一约束去重，不承诺 exactly-once。通知故障不回滚已提交的资金转账。

## 8. 身份、网关与地址

Keycloak realm 为 banking-lab，预置 alice、bob，两人 subject 固定并与账户 owner_sub 一致；具体 UUID 在实现计划中锁定。公开客户端 banking-postman 使用授权码 + PKCE，禁止通过密码模式绕过交互登录。提供浏览器/Postman 获取令牌步骤，测试脚本接受外部注入令牌。

用户令牌包含 transfer-api 与 notification-api 受众；服务分别验证自己的受众及签名、算法白名单、iss、exp/nbf。转账服务保密客户端 transfer-service 使用 Client Credentials，令牌仅面向 risk-api，并具有 risk:check 权限。凭据来自环境配置，服务令牌按到期时间缓存。

风控只接受目标受众、服务主体和 risk:check 权限均匹配的令牌；普通用户令牌不能调用风控接口。内部网络可达不代表有调用权限。notification API 使用 JWT sub 过滤数据，Consumer 头不充当最终用户身份。

学习环境统一签发者为 http://localhost:18080/realms/banking-lab，显式配置 Keycloak 对外 hostname。local 通过发布端口访问；compose、k8s 的服务使用可达的内部 token/JWKS URL，同时仍严格校验固定外部 issuer。浏览器在 k8s 阶段通过端口转发访问相同地址。启动联调必须验证真实返回的 iss，不能通过关闭 issuer 校验解决地址不一致。

Kong 的 JWT 插件使用 Keycloak 活跃 RS256 公钥，配置凭据 key 匹配上述完整 issuer，并显式验证 exp。Consumer 名称 keycloak-banking-lab 表示这个教学配置的签发者映射，不代表单个客户，也不能用于细分用户权限。Kong 基础插件不承担完整 audience/业务授权，后端继续完整验证。

公钥通过显式同步脚本更新，不假设 JWT 插件具备自动 OIDC discovery/JWKS 轮换。提供“身份平台重建或密钥轮换 -> 同步配置 -> 重测令牌”的操作步骤。Kong 限流第一版按客户端 IP，避免所有用户映射同一 Consumer 却误以为按用户计费/限流；本机测试固定同源 IP，验证到阈值返回 429。

风险接口只暴露集群内部 ClusterIP；local 调试端口只绑定回环地址。Compose 的业务网络、Broker 访问凭据与数据库权限单独配置。Kubernetes NetworkPolicy 仅在所选本地网络插件确实支持时启用并验证，不以写出 YAML 作为隔离有效的证明。

## 9. 部署与学习顺序

1. 环境：启动 Docker Desktop Linux 引擎，检查 docker version、docker compose version、JDK/Maven；暂不开 Kubernetes。先确认硬件资源再分配容器内存。
2. 基础设施及转账：Compose 启动依赖，迁移与预置账户落地；Windows IDE 运行转账服务，验证事务与幂等。未加认证的阶段只作回环地址开发测试，不作为完整验收版本。
3. 风控：Windows 两应用同步调用，加入超时、拒绝和不可用路径。
4. 通知：加入 Outbox、RabbitMQ、MySQL，验证重启、重复消息与死信。
5. 认证：导入 realm，绑定固定用户 subject，验证用户及服务令牌和越权。
6. Kong：先连 Windows 服务，再验证 JWT、路由、限流；调试入口保留用于开发，完整调用示例统一从 Kong 进入。
7. 全 Compose：应用容器化，调整 host 与容器地址，不改变业务契约。
8. 本地 Kubernetes：启用 Docker Desktop 集群，安装 KIC/Gateway API 前先验证版本兼容；用 Kustomize 管理本项目清单，Helm 仅安装 KIC 等基础组件。应用单副本，数据库/MQ 使用持久存储，补启动探针与健康检查。Kong 配置由 KIC 单一管理，不与手工 Admin API 双写。

只保留一套阶段内的启动方式；迁移到 Kubernetes 测试时关闭冲突的 Compose 端口，避免误测旧环境。数据卷的重置必须是独立明确命令，不混入普通启动/停止脚本。

## 10. 验收标准

- alice 初始 1000.00，bob 初始 500.00；alice 向 bob 转 100.00 后为 900.00 和 600.00，成功记录一条，最终通知一条。
- 同键同参数重放、多请求并发重放不重复扣款；同键不同参数在已有成功记录时为 409。
- 并发不同转账不能让余额为负，双方余额总额保持不变。测试分别重置数据，不假设前一用例状态。
- 参数边界、同账户、非 CNY、余额不足、冻结、风控 5000.00/5000.01 边界、黑名单均有明确结果。
- 风控超时或服务停止返回 503，不记账；金额规则拒绝返回 422。
- JWT 缺失、过期、错误 issuer/audience、普通用户访问风险接口、越权访问账户/转账/通知均被拒绝。
- MQ 停止时转账可提交、Outbox 留存；恢复后通知最终产生；消费者重启、重复事件不重复通知；毒消息进入死信。
- Redis 停止时基本信息查询降级；余额不会从缓存读取。
- Kong 限流产生 429；没有给风控配置外部路由；内部风险请求确实不经过 Kong，可通过访问日志确认。
- Compose 与 Kubernetes 均能按 README 完成端到端演示、停止、重启并保留数据。健康检查不把“进程存在”等同于“端到端功能可用”。

使用 JUnit、针对事务/并发/消息语义的集成测试及端到端脚本；真实 PostgreSQL/MySQL/Redis/RabbitMQ 的关键行为在容器上验证。Testcontainers 是否接入 Windows Docker Desktop 在环境阶段验证；不能用 H2 替代 PostgreSQL 锁语义测试。每个阶段只加入与当前功能相关的测试。

## 11. 实现者可以决定的细节

包名、内部类名、具体 SQL 索引命名、日志格式、与稳定版本兼容的依赖补丁、镜像版本、固定 UUID、端口是否因冲突调整，可在实现计划中确定并保持全仓一致。所有密钥、端口、启动参数必须有可运行示例与验证步骤。若兼容性验证改变主要技术选择，应更新本设计并说明原因。
