# 第五阶段：安全认证与授权开发流程回顾

本文按项目实际开发顺序，说明 Keycloak 配置、Java 代码、Spring 自动处理和验证方法。目的是能够根据本文回顾实现，并作为后续类似开发的参考。

## 先区分两份令牌

| 对比 | 用户令牌 A | 服务令牌 B |
| --- | --- | --- |
| 代表谁 | Alice 用户 | transfer-service 的服务账户 |
| 获取方式 | Authorization Code + PKCE S256 | Client Credentials |
| 谁携带 | Postman | RiskClient |
| 谁验证 | transfer-service | risk-service |
| 目标 audience | transfer-service | risk-service |
| 用途 | 操作本人账户 | 调用风控检查 |

两份 JWT 都由 Keycloak 签发。A 不会在代码中转换成 B；B 是应用单独申请的令牌。

## 1. 在 Keycloak 定义身份、客户端和权限

| 配置 | 我们做了什么 | 用途 |
| --- | --- | --- |
| Realm | 创建 banking-lab | 本练习的身份管理范围 |
| 用户 | 创建 Alice、Bob | 代表银行用户 |
| 用户客户端 | 创建 banking-lab-cli，开启 Authorization Code + PKCE S256 | Postman 登录并获取用户令牌 |
| 用户令牌 audience | 配置包含 transfer-service | 指定用户令牌的目标服务 |
| 服务客户端 | 创建 transfer-service，开启客户端认证和服务账户 | 用 Client ID 和 Secret 获取服务令牌 |
| 风控资源与角色 | 创建 risk-service 及客户端角色 risk.check | 定义风控调用权限 |
| 服务账户授权 | 给转账服务的服务账户分配 risk.check | 授予风控调用权限 |
| 服务令牌 audience | 配置包含 risk-service | 指定服务令牌的目标服务 |

Keycloak 负责验证登录或客户端凭据，并签发带有相应声明的 JWT。是否允许访问接口，由接收请求的微服务执行检查。

## 2. transfer-service 验证用户 JWT

在 transfer-service/pom.xml 添加依赖，版本由项目父配置管理：

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security-oauth2-resource-server</artifactId>
</dependency>
```

在 application.yaml 的 spring.security.oauth2 下配置：

```yaml
resourceserver:
  jwt:
    issuer-uri: http://localhost:18080/realms/banking-lab
    audiences:
      - transfer-service
```

创建 transfer-service 的 SecurityConfig，核心规则如下（片段）：

```java
.authorizeHttpRequests(auth -> auth
        .requestMatchers("/actuator/health").permitAll()
        .requestMatchers("/api/**").authenticated()
        .anyRequest().denyAll())
.oauth2ResourceServer(resourceServer ->
        resourceServer.jwt(Customizer.withDefaults()))
```

实际配置还包括无状态会话、关闭 CSRF 和错误分派放行。当前接口使用 Authorization Bearer 请求头认证。

```mermaid
flowchart LR
    A["我们：依赖和 YAML"] --> B["我们：SecurityFilterChain"]
    B --> C["Spring：提取 Bearer Token"]
    C --> D["Spring：验签并验证 issuer、时效、audience"]
    D --> E["Spring：建立 Authentication，principal 为 Jwt"]
    E --> F["允许进入控制器"]
```

Keycloak 使用私钥签名，Spring 获取其公开的验证密钥并验证签名。公钥通常会缓存，不是每次业务请求都将 JWT 发回 Keycloak 验证。

## 3. 把用户身份接入控制器和业务层

TransferController 移除固定 Alice 身份，通过方法参数取得已认证的主体：

```java
@AuthenticationPrincipal Jwt jwt
```

将用户 ID 传给业务层：

```java
transferService.transfer(
        jwt.getSubject(),
        idempotencyKey,
        transferRequest
);
```

JWT 的来源如下：

```mermaid
sequenceDiagram
    autonumber
    actor U as Alice
    participant P as Postman
    participant K as Keycloak
    participant S as transfer-service Spring Security
    participant C as TransferController
    participant B as TransferService / 数据库
    P->>K: 授权请求，携带 PKCE challenge
    U->>K: 用户名和密码登录
    K-->>P: 回调返回授权码 code
    P->>K: code + verifier 请求 Token 端点
    K-->>P: 用户 Access Token A
    Note over P,K: Postman 处理 PKCE 和令牌交换；Keycloak 验证并签发 JWT
    P->>S: POST /api/transfers，Bearer A
    S->>S: 提取令牌、验签、验证声明
    S->>S: 建立 Authentication，principal 是 Jwt
    S->>C: 注入 @AuthenticationPrincipal Jwt jwt
    Note over C: 我们：jwt.getSubject() 取得用户 ID
    C->>B: transfer(sub, 幂等键, 请求)
    Note over B: 我们：付款账户 owner_sub 必须匹配用户 sub
```

Jwt 对象不是注解生成的令牌。Spring 验证请求头中的令牌并建立认证结果；Spring MVC 参数解析器再把 principal 注入控制器参数。

用户身份必须取自已验证的 JWT，不能信任客户端在请求正文中自行填写的身份。

## 4. 增加账户归属授权

将本地预置账户的 owner_sub 与 Keycloak 用户 ID 关联；不修改已执行的 Flyway 迁移、历史转账和旧事件。

| 入口 | 代码操作 | 拒绝方式 |
| --- | --- | --- |
| 查询账户和余额 | AccountController / AccountRepository 按账户 ID 和 owner_sub 查询 | 不存在或不属于本人统一 404 |
| 发起转账 | TransferService 比较付款账户 owner_sub 与发起者 sub | 不匹配返回 403 |

查询的核心 SQL：

```sql
WHERE id = ? AND owner_sub = ?
```

转账的核心约束：

```text
付款账户.owner_sub == 已认证用户的 sub
```

不要给收款账户添加同样的本人归属限制，用户可以向其他人的账户转账。

当前余额查询方法接收 Jwt 后读取 subject；以后整理代码时，也可以与账户详情查询统一，让控制器只向 Repository 传 ownerSub 字符串。这个整理不影响本阶段的授权机制。

## 5. 让risk-service 验证服务 JWT 和权限

添加同样的资源服务器依赖，配置目标 audience 为 risk-service：

```yaml
resourceserver:
  jwt:
    issuer-uri: http://localhost:18080/realms/banking-lab
    audiences:
      - risk-service
```

在 risk-service 的 SecurityConfig 中，通过 JwtAuthenticationConverter 读取：

```text
resource_access → risk-service → roles → risk.check
```

找到角色时返回：

```java
new SimpleGrantedAuthority("risk.check")
```

没找到时返回空权限列表。只读取 risk-service 下的角色，其他客户端的同名角色不计入。此自定义提取器替换默认的 scope 权限提取，当前接口只检查 risk.check。

对接口配置：

```java
.requestMatchers(HttpMethod.POST, "/internal/risk/check")
.hasAuthority("risk.check")
```

```mermaid
flowchart TD
    A["收到服务 JWT"] --> B{"Spring：JWT 验证通过？"}
    B -->|否| C["401"]
    B -->|是| D["我们的转换器：提取 risk.check"]
    D --> E{"Spring：拥有 risk.check？"}
    E -->|否| F["403"]
    E -->|是| G["执行 RiskCheckController"]
    G --> H["我们的业务规则：金额上限、收款账户黑名单"]
```

audience 表示令牌用于哪个服务；角色表示允许执行什么操作。当前角色授予转账服务的服务账户，但角色检查本身并不等同于校验 OAuth2 授权方式。

## 6. transfer-service 配置 OAuth2 Client

转账服务同时承担两个职责：resourceserver 验证入站用户令牌，client 获取出站服务令牌。

添加依赖：

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security-oauth2-client</artifactId>
</dependency>
```

在 spring.security.oauth2 下保留 resourceserver，并添加：

```yaml
client:
  registration:
    risk-client:
      provider: keycloak
      client-id: transfer-service
      client-secret: ${TRANSFER_CLIENT_SECRET}
      authorization-grant-type: client_credentials
      client-authentication-method: client_secret_basic
  provider:
    keycloak:
      token-uri: http://localhost:18080/realms/banking-lab/protocol/openid-connect/token
```

引用链：

```text
代码 withClientRegistrationId("risk-client")
  → registration.risk-client
  → provider: keycloak
  → provider.keycloak.token-uri
```

Spring Boot 将注册和 provider 配置组装成 ClientRegistration，放进 ClientRegistrationRepository，令牌管理器通过它获取 Token URL 和凭据等信息。

Secret 通过启动环境变量提供，不写入 YAML 或提交 Git。

## 7. 创建服务令牌管理器

在 OAuth2ClientConfig 中配置以下组件：

| 组件 | 职责 |
| --- | --- |
| tokenRestClient | 请求 Keycloak，连接超时 1 秒、读取超时 2 秒 |
| 表单和令牌响应转换器 | 写出 OAuth2 表单、读取令牌响应 |
| OAuth2 错误处理器 | 解析 Token 端点错误 |
| ClientCredentialsOAuth2AuthorizedClientProvider | 执行 Client Credentials 申请 |
| AuthorizedClientServiceOAuth2AuthorizedClientManager | 协调获取、保存和复用 |
| OAuth2AuthorizedClientService | 保存已授权客户端；当前默认使用进程内存 |

新版 API 使用 configureMessageConverters，显式添加表单和 OAuth2 令牌响应转换器；使用双参数 defaultStatusHandler 适配 OAuth2ErrorResponseErrorHandler，避免旧重载的弃用提示。

进程重启后内存记录消失，下次重新申请。多个实例各自保存；当前不需要 Redis 或业务数据库共享令牌。

## 8. 在 RiskClient 中使用服务令牌

创建本地授权请求：

```java
var request = OAuth2AuthorizeRequest
        .withClientRegistrationId("risk-client")
        .principal("transfer-service")
        .build();
```

以上只是构造请求对象，没有立刻请求 Keycloak。调用 authorize 后，才查询已有令牌或申请新令牌：

```java
var client = authorizedClientManager.authorize(request);
String token = client.getAccessToken().getTokenValue();
```

实际实现检查 client 为 null 的情况，并转换为 503。随后在风控请求上设置：

```java
.headers(headers -> headers.setBearerAuth(token))
```

两处 principal 的区别：

| 写法 | 含义 |
| --- | --- |
| @AuthenticationPrincipal Jwt jwt | 当前入站请求已认证的主体，由 Spring 注入 |
| principal("transfer-service") | 出站令牌管理使用的本地主体名称 |

本地存储按 registrationId + principalName 查找；真正向 Keycloak 认证依靠 YAML 中的 Client ID 和 Secret。本地主体名称不会改变签发令牌的 sub 或 azp，也不会发送给风控充当身份凭据。

```mermaid
sequenceDiagram
    participant R as RiskClient
    participant M as Spring 令牌管理器
    participant I as 进程内存存储
    participant K as Keycloak
    participant S as risk-service
    R->>M: authorize(risk-client, 本地主体名称)
    M->>I: 查找已授权客户端和令牌
    alt 有可复用的有效令牌
        I-->>M: 已保存的令牌
    else 需要新令牌
        M->>K: Client Credentials 和客户端凭据
        K-->>M: 签发服务 JWT B
        M->>I: 保存授权客户端
    end
    M-->>R: OAuth2AuthorizedClient
    R->>R: 读取 Access Token 字符串
    R->>S: 风控 HTTP 请求，Bearer B
    Note over S: Spring 验证 JWT；我们的转换器映射角色；接口规则检查权限
    S-->>R: 风控结果
```

Client Credentials 通常通过重新申请取得新 Access Token，不依赖 Refresh Token。缓存的令牌不会因为角色分配被移除而自动改写；权限测试需要获取新令牌。

## 9. 失败处理和资金事务

RiskClient 捕获 OAuth2AuthorizationException 和 RestClientException，将令牌获取失败或 HTTP 调用失败映射成 503；正常风控响应中的 allowed=false 映射为 422。

```mermaid
flowchart TD
    A["用户 JWT A"] --> B{"转账服务 JWT 验证通过？"}
    B -->|否| C["401"]
    B -->|是| D["控制器读取用户 sub"]
    D --> E{"取得服务 JWT B 并成功调用风控？"}
    E -->|否| F["503，不修改余额"]
    E -->|是| G{"风控业务允许？"}
    G -->|否| H["422，不修改余额"]
    G -->|是| I["进入事务并锁定账户"]
    I --> J{"付款账户归属匹配用户 sub？"}
    J -->|否| K["403，事务回滚"]
    J -->|是| L["检查账户状态、币种和余额"]
    L --> M["同一事务写余额、转账记录、Outbox"]
```

本图为新转账的正常主路径，省略幂等重放等分支。风控 HTTP 调用在数据库事务及账户锁之前，避免等待 HTTP 时持有账户锁。

| 情况 | 风控接口响应 | 转账接口响应 |
| --- | --- | --- |
| 服务 JWT 无效或 audience 错误 | 401 | RiskClient 映射为 503 |
| 服务 JWT 有效但缺 risk.check | 403 | RiskClient 映射为 503 |
| 风控规则拒绝 | 200，allowed=false | 422 |
| 用户无权操作付款账户 | 不属于风控角色检查 | 业务授权返回 403 |

## 10. 验证清单和结果边界

以下核心结果依据用户在聊天中的反馈，助手未重新执行联调：

| 验证 | 用户报告结果 |
| --- | --- |
| Alice 正常转账及重放 | 201 → 200，同一转账 ID，只扣款一次 |
| Alice 从 Bob 账户扣款 | 403，余额不变 |
| 服务账户移除 risk.check 后获取新令牌 | 风控返回 403 |
| 恢复角色并获取新令牌 | 风控返回 200 |
| 错误服务 Secret 并重启应用 | 转账返回 503，余额不变 |
| 恢复 Secret 后重试失败请求 | 首次 201，重放 200，只扣款一次 |

无令牌、错误用户令牌、查询归属、错误 audience 等用例已提供指导，但并非每项都有独立明确反馈，不能据此宣称全部安全场景已验证。本阶段完成核心学习链路，不等于生产银行安全体系。

## 以后从哪里开始开发

1. 明确调用代表用户还是服务自身，本项目风控调用选择服务自身。
2. 在 Keycloak 定义目标 audience、角色和调用方权限。
3. 给被调用服务添加资源服务器依赖、JWT 配置、权限规则。
4. 用 Postman 验证 401、403 和 200。
5. 给调用方配置 OAuth2 Client 注册和凭据环境变量。
6. 配置令牌管理器，在 HTTP 调用中添加 Bearer 服务令牌。
7. 处理超时、令牌错误和业务拒绝，避免失败后继续修改业务数据。
8. 验证成功、失败、恢复、幂等重试和余额变化。

| 回顾问题 | 代码入口 |
| --- | --- |
| 用户 JWT 如何验证 | transfer-service SecurityConfig / application.yaml |
| 用户 ID 从哪里取得 | TransferController 的 @AuthenticationPrincipal |
| 用户可以操作哪些账户 | TransferService / AccountController / AccountRepository |
| 服务 JWT 如何取得 | OAuth2ClientConfig / client 注册配置 |
| 服务 JWT 在哪里发送 | RiskClient |
| 风控调用权限在哪里检查 | risk-service SecurityConfig |

## 官方参考

- [Spring Security：JWT 资源服务器](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
- [Spring Security：OAuth2 Client 核心接口](https://docs.spring.io/spring-security/reference/servlet/oauth2/client/core.html)
- [Spring Security：授权方式与 Token 客户端](https://docs.spring.io/spring-security/reference/servlet/oauth2/client/authorization-grants.html)
- [Keycloak 管理文档](https://www.keycloak.org/docs/latest/server_admin/index.html)
