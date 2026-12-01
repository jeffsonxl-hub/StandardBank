# Authentication & Authorization 学习笔记

> 身份认证与授权：JWT、OAuth 2.0、OpenID Connect、SAML、API Keys

- 视频：[Authentication/Authorization](https://www.youtube.com/watch?v=wPLjmVvZsTk)
- 讲师：Orkhan Gasanov；时长：27:53
- [配套 GitHub](https://github.com/Orkhan-1/Concepts)
- 来源：视频自动生成英文字幕；Spring Security、银行架构、面试题及技术纠正为扩展内容，代码未经运行验证。

## 1. 核心知识体系

```mermaid
flowchart TD
 IAM[Identity and Access Management] --> AuthN[Authentication: Who are you?]
 IAM --> AuthZ[Authorization: What can you do?]
 AuthN --> Basic[Basic Auth / NTLM / Session]
 AuthN --> OIDC[OpenID Connect / SAML]
 AuthZ --> OAuth[OAuth 2.0 / Scope / RBAC / ABAC]
 OIDC --> JWT[JWT: Token format]
 OAuth --> JWT
```

JWT 是令牌格式，OAuth 2.0 是授权框架，OIDC 是建立在 OAuth 2.0 之上的身份认证协议。

## 2. Authentication vs. Authorization

| 对比 | Authentication | Authorization |
|---|---|---|
| 中文 | 身份认证 | 权限授权 |
| 问题 | Who are you? | What are you allowed to do? |
| 机制 | 密码、MFA、OIDC、SAML | OAuth 2.0、RBAC、ABAC |
| HTTP | 401 Unauthorized（缺少有效认证） | 403 Forbidden（拒绝访问） |

银行场景：认证验证客户身份；授权判断客户是否有权查询指定账户、发起转账或审批交易。认证成功不意味着拥有所有资源的访问权限。

## 3. Basic Authentication、NTLM、API Key

### 3.1 HTTP Basic Authentication（01:26）

每次请求携带 Base64 编码的用户名和密码。

```http
Authorization: Basic YWRtaW46cGFzc3dvcmQ=
```

```java
String credentials = username + ":" + password;
String encoded = Base64.getEncoder().encodeToString(
    credentials.getBytes(StandardCharsets.UTF_8));
String authorization = "Basic " + encoded;
```

Base64 是编码而不是加密；必须使用 HTTPS。复杂银行系统不宜直接将其作为主要认证方式。

### 3.2 NTLM & Kerberos

| 技术 | 核心机制 | 场景 |
|---|---|---|
| NTLM | Challenge-Response | 传统 Windows 网络 |
| Kerberos | Ticket-based Authentication | Active Directory、企业内部认证 |

NTLM 避免直接发送明文密码；Kerberos 使用 Ticket 访问多个服务。

### 3.3 API Key

```http
X-API-Key: your-api-key
```

用于识别第三方应用或服务。简单、易集成，但本身没有标准化用户身份、动态授权和刷新机制。Gateway 可结合限流、Quota、IP Allowlist；密钥应妥善保存、轮换和撤销。

## 4. Session-based Authentication（04:14）

```mermaid
sequenceDiagram
 participant C as Browser
 participant S as Spring Boot
 participant R as Session Store
 C->>S: Login credentials
 S->>R: Create session
 S-->>C: Set-Cookie: JSESSIONID
 C->>S: Request + Cookie
 S->>R: Lookup session
 R-->>S: User context
 S-->>C: HTTP 200
```

```http
Set-Cookie: JSESSIONID=abc123; HttpOnly; Secure
```

```http
Cookie: JSESSIONID=abc123
```

有状态认证：服务器保存用户登录状态。必须验证 Session 的有效性、身份及过期时间。多实例部署可使用 Spring Session + Redis 共享 Session。

```mermaid
flowchart TD
 LB[Load Balancer] --> A[Spring Boot 1]
 LB --> B[Spring Boot 2]
 LB --> C[Spring Boot 3]
 A --> R[Redis Shared Session Store]
 B --> R
 C --> R
```

## 5. JWT — JSON Web Token（05:58）

### 5.1 Structure

普通签名 JWT：`Base64Url(Header).Base64Url(Payload).Base64Url(Signature)`。

Header:
```json
{"alg":"RS256","typ":"JWT"}
```

Payload:
```json
{
  "sub": "user123",
  "iss": "https://auth.bank.example",
  "aud": "payment-service",
  "roles": ["CUSTOMER"],
  "iat": 1795953600,
  "exp": 1795954500
}
```

Signature:
```text
Sign(Base64Url(Header) + "." + Base64Url(Payload), SigningKey)
```

| Claim | 含义 |
|---|---|
| sub | Subject，主体标识 |
| iss | Issuer，签发者 |
| aud | Audience，目标接收方 |
| iat | Issued At，签发时间 |
| exp | Expiration，过期时间 |
| nbf | Not Before，生效时间 |
| jti | JWT ID，唯一标识 |
| scope | 授权范围 |
| roles | 自定义角色 Claim |

### 5.2 签发与验证

```mermaid
sequenceDiagram
 participant C as Client
 participant A as Auth Server
 participant R as Resource Server
 C->>A: Login
 A->>A: Authenticate and sign
 A-->>C: JWT
 C->>R: Request + Bearer token
 R->>R: Validate signature, claims and permissions
 R-->>C: Protected resource
```

```http
GET /api/payments
Authorization: Bearer eyJhbGciOiJSUzI1NiJ9...
```

验证可信算法及签名、Issuer、Audience、有效期和业务权限。

### 5.3 HS256 vs. RS256

| 对比 | HS256 | RS256 |
|---|---|---|
| 算法 | HMAC SHA-256 | RSA SHA-256 |
| 密钥 | Shared Secret | Private/Public Key |
| 验证方能否签发 | 可以 | 仅持有公钥时不可以 |
| 分发 | 共享密钥 | JWKS 分发公钥 |
| 场景 | 简单可信系统 | 分布式微服务、SSO |

```mermaid
flowchart LR
 A[Auth Server] -->|Private key signs| T[JWT]
 T --> R[Resource Server]
 A -->|JWKS public key| R
 R --> V[Verify signature]
```

### 5.4 Encoding vs. Encryption vs. Signature（09:49）

| 机制 | 目的 |
|---|---|
| Encoding | 改变表示形式 |
| Encryption | 保护机密性 |
| Signature | 验证来源及完整性 |

普通签名 JWT 的 Header/Payload 可读，不应放入密码、银行卡号等敏感数据。签名不是加密。修改 Payload 的 CUSTOMER 为 ADMIN 后，原始签名验证失败；使用错误密钥同样失败。可使用本地测试工具验证，避免向第三方网站提交真实生产令牌或密钥。

## 6. OAuth 2.0 — Authorization Framework（13:10）

允许应用在不取得用户密码的情况下访问受保护资源。

| Role | 职责 |
|---|---|
| Resource Owner | 资源所有者，通常是用户 |
| Client | 请求资源的应用 |
| Authorization Server | 授权及签发 Token |
| Resource Server | 提供受保护 API |

### 6.1 Authorization Code Flow + PKCE

```mermaid
sequenceDiagram
 participant U as User/Browser
 participant C as Client
 participant A as Authorization Server
 participant R as Resource Server
 U->>C: Visit app
 C-->>U: Redirect to authorize
 U->>A: Authorization request + code challenge
 A->>U: Login / consent
 U->>A: Authenticate / approve
 A-->>U: Redirect with code and state
 U->>C: Callback with code
 C->>A: POST /token + code verifier
 A-->>C: Access token + optional refresh token
 C->>R: Bearer access token
 R->>R: Validate token and scope
 R-->>C: Resource
 C-->>U: Response
```

Authorization request:
```http
GET /authorize?response_type=code
&client_id=bank-app
&redirect_uri=https://app.example/callback
&scope=payments.read
&state=random_state
&code_challenge=challenge
&code_challenge_method=S256
```

Callback:
```http
https://app.example/callback?code=authorization_code&state=random_state
```

Token exchange:
```http
POST /token
Content-Type: application/x-www-form-urlencoded

grant_type=authorization_code
&code=authorization_code
&client_id=bank-app
&redirect_uri=https://app.example/callback
&code_verifier=original_verifier
```

Confidential Client 还须按注册方式完成客户端认证（Client Secret、private_key_jwt 或 mTLS）。

```json
{
  "access_token": "access-token-value",
  "token_type": "Bearer",
  "expires_in": 900,
  "refresh_token": "refresh-token-value"
}
```

```http
GET /api/payments
Authorization: Bearer access-token-value
```

### 6.2 Access Token vs. Refresh Token

| 对比 | Access Token | Refresh Token |
|---|---|---|
| 用途 | 访问 API | 获取新 Access Token |
| 有效期 | 通常较短 | 通常较长 |
| 接收方 | Resource Server | Authorization Server |
| 泄露风险 | 未授权访问资源 | 持续获取新令牌 |

生产环境考虑 Refresh Token Rotation、Revocation 和重放检测。

### 6.3 Grant Types（补充）

| Grant Type | 场景 |
|---|---|
| Authorization Code + PKCE | Web、移动端用户授权 |
| Client Credentials | Machine-to-Machine |
| Refresh Token | 刷新 Access Token |
| Device Authorization | 输入受限设备 |

后台自动化服务通常考虑 Client Credentials；用户登录考虑 OIDC Authorization Code Flow。

## 7. OpenID Connect — OIDC（18:04）

OIDC 在 OAuth 2.0 基础上增加标准身份认证能力。

| 对比 | OAuth 2.0 | OIDC |
|---|---|---|
| 目的 | Authorization | Authentication |
| Token | Access Token | ID Token + Access Token（授权码流程） |
| 格式 | JWT 或 Opaque Token | ID Token 为 JWT |
| 用户身份 | 无统一标准 | Standard Claims |
| UserInfo | 未定义 | 已定义 |
| 场景 | API Access | SSO、用户登录 |

```http
scope=openid profile email payments.read
```

```json
{"access_token":"...","id_token":"...","refresh_token":"...","token_type":"Bearer","expires_in":900}
```

### 7.1 ID Token vs. Access Token

```mermaid
flowchart TD
 A[Authorization Server] --> I[ID Token]
 A --> T[Access Token]
 I --> C[Client Application: Verify identity]
 T --> R[Resource Server: Authorize API access]
```

ID Token 面向 Client，Access Token 面向 Resource Server。不要将 ID Token 用作普通业务 API 的 Access Token。OIDC 还需按场景验证 nonce、issuer、audience、有效期等。

### 7.2 是否需要内部 JWT？（22:37）

```mermaid
flowchart TD
 A[User Login] --> B[External Identity Provider]
 B --> C[Return ID Token]
 C --> D[Application Backend]
 D --> E[Validate ID Token]
 E --> F[Issue Internal JWT if necessary]
 F --> G[Client / Internal Services]
```

可自定义 Claims、有效期和内部信任体系，但并非 OIDC 强制流程。若现有授权服务器能签发符合业务 API 要求的 Access Token，无须重复签发。跨安全域可考虑标准 Token Exchange，避免每个业务服务自行签发。

## 8. Authorization Server & Identity Provider（25:10）

职责：用户认证（通常集成 IdP）、Client Registration、Authorization Code 管理、Access/ID Token 签发、Refresh Token 管理、密钥及 JWKS、Revocation、Introspection。

| 产品或框架 | 定位 |
|---|---|
| Keycloak | 开源 IAM |
| Spring Authorization Server | Java 授权服务器实现 |
| Okta | 企业身份管理 |
| Auth0 | 认证授权平台 |
| Microsoft Entra ID | 企业身份管理和 SSO |

| Spring 角色 | 职责 |
|---|---|
| OAuth2 Client | 发起 OAuth 2.0/OIDC 流程 |
| OAuth2 Resource Server | 验证 Access Token、保护 API |
| Authorization Server | 签发及管理 Token |

银行系统通常优先集成成熟 IAM，而不是自行开发完整平台。

## 9. SAML（26:08）

Security Assertion Markup Language：基于 XML 的身份联合标准，用于企业 SSO。

- IdP：Identity Provider，认证用户、签发 Assertion。
- SP：Service Provider，提供应用并验证 Assertion。

```mermaid
sequenceDiagram
 participant U as Browser
 participant S as Service Provider
 participant I as Identity Provider
 U->>S: Access app
 S-->>U: Redirect with AuthnRequest
 U->>I: SAML AuthnRequest
 I->>U: Login form
 U->>I: Authenticate
 I-->>U: Signed SAML Response
 U->>S: POST to ACS
 S->>S: Validate response/assertion
 S-->>U: Establish session
```

```xml
<Assertion>
    <Issuer>Corporate-IdP</Issuer>
    <Subject><NameID>user@company.com</NameID></Subject>
    <AttributeStatement>
        <Attribute Name="role"><AttributeValue>Manager</AttributeValue></Attribute>
    </AttributeStatement>
    <Signature>...</Signature>
</Assertion>
```

SP 使用可信 IdP 公钥证书验证签名，并检查 Audience、有效期、Recipient、请求关联及重放风险。XML 为简化示例。

| 对比 | SAML 2.0 | OIDC |
|---|---|---|
| 格式 | XML | JSON/JWT |
| 凭证 | SAML Assertion | ID Token |
| 场景 | 企业 Web SSO | Web、移动端、现代应用 |
| API 集成 | 相对复杂 | 与 OAuth 2.0 自然集成 |
| 提供者 | IdP | OpenID Provider |

## 10. 横向对比

| 技术 | 定位 | 凭据 | 场景 |
|---|---|---|---|
| Basic Auth | 身份认证 | 用户名密码 | 简单接口 |
| NTLM | 身份认证 | Challenge-Response | 传统 Windows |
| Kerberos | 身份认证 | Ticket | 企业网络 |
| API Key | 调用方识别 | Secret Key | 第三方 API |
| Session | 登录状态管理 | Session ID | Web |
| JWT | Token 格式 | Signed Token | 分布式系统 |
| OAuth 2.0 | 授权框架 | Access Token | API 授权 |
| OIDC | 身份认证协议 | ID Token | 现代 SSO |
| SAML | 身份联合标准 | XML Assertion | 企业 SSO |

这些技术不属于同一层次，也不互斥。例如 OIDC 使用 JWT；OAuth 2.0 可使用 JWT Access Token；OIDC 登录后可使用 Session 管理登录状态。

## 11. 银行微服务安全架构（扩展）

```mermaid
flowchart TD
 C[Web / Mobile Client] --> I[Identity Provider: Keycloak / IAM / MFA]
 C -->|Access Token| G[Kong API Gateway: TLS / Validation / Rate Limiting / Routing]
 I -.->|JWKS| G
 subgraph K[Kubernetes Cluster]
 A[Account Service: Spring Security / Business Authz]
 P[Payment Service: Spring Security / Business Authz]
 O[Order Service: Spring Security / Business Authz]
 A <-->|mTLS / scoped token| P
 P <-->|mTLS / scoped token| O
 end
 G --> A
 G --> P
 G --> O
 A --> D[(Database)]
 P --> R[(Redis)]
 O --> L[Audit System]
```

| Component | Responsibility |
|---|---|
| IdP | 用户认证、MFA、与授权服务器集成 |
| API Gateway | Token 验证、限流、路由、入口权限控制 |
| Spring Security | Token 验证、方法级权限控制 |
| Business Service | 账户归属、交易权限及业务规则 |
| Redis | Session、缓存、必要撤销状态 |
| Kubernetes | 部署、网络隔离、Secret 管理 |
| Audit System | 安全事件、访问记录、审计 |

### 11.1 Spring Security Resource Server 流程

```mermaid
flowchart TD
 A[HTTP Request + Bearer Token] --> B[SecurityFilterChain]
 B --> C[BearerTokenAuthenticationFilter]
 C --> D[AuthenticationManager]
 D --> E[JwtAuthenticationProvider]
 E --> F[JwtDecoder]
 F --> G{JWT Valid?}
 G -->|No| H[401 Unauthorized]
 G -->|Yes| I[JwtAuthenticationConverter]
 I --> J[SecurityContextHolder]
 J --> K{Authorization}
 K -->|Denied| L[403 Forbidden]
 K -->|Allowed| M[Controller / Service]
```

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: https://auth.example.com/realms/bank
```

```java
@Bean
SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/admin/**").hasAuthority("SCOPE_admin")
            .requestMatchers("/api/payments/**").hasAuthority("SCOPE_payments.read")
            .anyRequest().authenticated())
        .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
        .sessionManagement(session -> session.sessionCreationPolicy(
            SessionCreationPolicy.STATELESS));
    return http.build();
}
```

教学简化配置：生产环境须明确 Audience、HTTP Method 权限及 CSRF 策略；方法级权限须启用 `@EnableMethodSecurity`。

```java
@PreAuthorize("hasAuthority('SCOPE_payments.read')")
@GetMapping("/payments/{accountId}")
public List<Payment> getPayments(@PathVariable Long accountId) {
    accountSecurity.checkOwnership(accountId);
    return paymentService.findByAccountId(accountId);
}
```

拥有 payments.read 不代表可以查询其他客户账户。必须防止 BOLA（Broken Object Level Authorization）。

## 12. 视频技术细节辨析

| 视频涉及观点 | 严谨理解 |
|---|---|
| JWT 只能由签发者验证 | HS256 使用共享密钥，RS256 公钥持有者可独立验证 |
| 签名加密 Header/Payload | 签名不是加密，不提供机密性 |
| JWT 直接验证权限 | 还须校验 Claims、Scope、资源归属、业务规则 |
| Access Token 可用公钥验证 | JWT Access Token 可如此验证；Opaque Token 通常需 Introspection |
| ID Token 可传给下游使用 | 不应作为普通业务 API 访问凭证 |
| Token 可放 Local Storage | 存在 XSS 窃取风险，考虑 BFF 和安全 Cookie |
| Session ID 存在即可访问 | 必须验证真实有效、未过期及对应身份 |
| 应用需要重新签发 JWT | 可选架构决策，并非 OIDC 必需 |

## 13. Technical Lead 面试问答

### Q1. What is the difference between authentication and authorization?
Authentication verifies who the user is, while authorization determines what the authenticated user is allowed to access or perform.

### Q2. What is the difference between JWT and OAuth 2.0?
JWT is a token format, whereas OAuth 2.0 is an authorization framework. OAuth 2.0 can use JWTs or opaque tokens as access tokens.

### Q3. How does a resource server validate a JWT?
It verifies the signature using a trusted key, validates the issuer, audience, expiration time and other required claims, and then checks the permissions associated with the requested resource.

### Q4. Why is RS256 commonly used in microservices?
RS256 separates token signing from token verification. The authorization server retains the private key, while resource servers use the public key to verify tokens independently.

### Q5. What is the difference between OAuth 2.0 and OpenID Connect?
OAuth 2.0 provides delegated authorization. OpenID Connect adds an identity layer on top of OAuth 2.0, allowing applications to authenticate users through a standardized ID token.

### Q6. What is the difference between an ID token and an access token?
An ID token provides identity information to the client application. An access token grants access to protected resources and is presented to the resource server.

### Q7. How would you revoke a JWT before it expires?
I would consider short-lived access tokens, refresh token revocation, a token denylist, or token introspection, depending on the required revocation speed and architectural constraints. Refresh token revocation alone does not immediately invalidate an already issued access token.

### Q8. If the API Gateway already validates JWTs, why should microservices still perform authorization?
The gateway handles perimeter security, but individual services must enforce business-specific and resource-level authorization. In a banking system, a valid token does not automatically grant access to every account or transaction.

## 14. 实战学习任务

在现有 Spring Boot Product / PurchaseOrder 项目中实践：

- [ ] JWT：理解 HS256、RS256、Claims 和签名验证。
- [ ] Keycloak：Docker 部署，创建 Realm、Client、User、Role。
- [ ] Spring Security：配置 OAuth2 Resource Server。
- [ ] Postman：获取 Access Token，访问受保护 API。
- [ ] 权限控制：Scope、Role、资源归属。
- [ ] 异常测试：过期、篡改、错误 Audience、权限不足。
- [ ] Kong：Token Validation 和 Rate Limiting。
- [ ] 服务间认证：Client Credentials、mTLS、服务身份管理。
- [ ] 英语复述：认证、授权、Token 签发及验证全过程。

## 15. 最终总结

1. Authentication — Who are you?
2. Authorization — What are you allowed to do?
3. JWT — A standardized token format.
4. OAuth 2.0 — A delegated authorization framework.
5. OIDC — An identity layer built on top of OAuth 2.0.
6. SAML — An XML-based federated identity standard.

Technical Lead 面试重点：完整解释从用户登录、Token 签发、Gateway 验证、Spring Security 验证到业务权限控制、密钥轮换、撤销与安全审计的完整生命周期。
