# Spring Security 学习与复习指南

> 下次回来先看第 1 节，再按第 8 节实际操作。想改代码时查第 9 节。
>
> 整理日期：2026-11-25。依据：[语雀 SpringSecurity 教程](https://www.yuque.com/captain_of_the_sky/dgriyf/iytuyk8dy1ef3h02?singleDoc#SLpq8)及本仓库当前源码。本文覆盖原文全部章节主题；原文中的视频、外链文章及未呈现为正文的图示不作逐项转录。

## 1 五分钟回顾 当时学了什么

你搭建的是一套 **Spring Security + MySQL + JWT + Redis 的登录和权限系统**，主要代码在 `JWT_Token_Demo`。

只要记住这条主线：

```text
登录：用户名密码 → 数据库查用户和权限 → Spring 校验密码 → 返回 JWT，Redis 保存登录信息
访问：请求携带 JWT → 校验签名和有效期 → Redis 查登录信息 → 恢复身份 → 检查权限 → 执行业务
退出：删除 Redis 登录信息 → 原 token 无法再通过当前系统的登录校验
```

| 要回答的问题 | 对应知识 | 你做了什么 |
| --- | --- | --- |
| 你是谁 | 认证 Authentication | 自定义登录接口、数据库用户查询、BCrypt 校验 |
| 下次请求怎么认出你 | 身份恢复 | JWT 过滤器把用户放进 `SecurityContextHolder` |
| 你能做什么 | 授权 Authorization | RBAC 查权限，`@PreAuthorize` 校验 |
| 怎么让登录失效 | 登录状态管理 | Redis TTL、tokenId 比较、退出删除缓存 |
| 失败后怎么响应 | 异常处理 | 未认证和权限不足各自的处理器 |
| 前端不同端口能否调用 | CORS | MVC 跨域配置 + Security 接入 |

**JWT 合法不等于本系统允许访问。** 当前系统还要求 Redis 中有该用户的有效登录记录，且 tokenId 一致。

### 知识结构图

```mermaid
flowchart TD
    A[Spring Security] --> B[认证：你是谁]
    A --> C[授权：能做什么]
    A --> D[请求配套处理]
    B --> B1[UserDetailsService 查询用户]
    B --> B2[PasswordEncoder 校验密码]
    B --> B3[JWT 和 Redis 管理登录]
    C --> C1[RBAC 查询权限]
    C --> C2[Authentication 携带权限]
    C --> C3[URL 规则和方法注解]
    D --> D1[未认证和权限不足响应]
    D --> D2[CORS 跨域]
    D --> D3[CSRF 防护条件]
```

如果阅读器不支持 Mermaid，上面的文字主线和表格也能独立阅读。可用支持 Mermaid 的 Markdown 阅读器预览这些图。

## 2 先区分教程版本和当前项目

原教程从 Spring Boot **2.5.0** 的入门案例开始；本仓库根 POM 声明的是 **4.1.2**、Java **17**。这些是文件中的配置值，不代表本次已完成依赖解析和启动验证。

| 教程中的写法 | 当前项目中的写法或理解 |
| --- | --- |
| 继承 `WebSecurityConfigurerAdapter` | 用 `@Bean SecurityFilterChain` 配置；不需要继承旧适配器 |
| `@EnableGlobalMethodSecurity` | 当前实际使用 `@EnableMethodSecurity` |
| `antMatchers` 一类旧匹配写法 | 当前用 `requestMatchers` 和 Lambda DSL |
| `javax.servlet` | 当前 Servlet 类型来自 `jakarta.servlet` |
| `FilterSecurityInterceptor` 做权限校验 | 这是原教程的旧链路描述；现代 `authorizeHttpRequests` 使用的请求授权组件不同，方法授权另走代理拦截 |
| 默认登录页、user 和控制台密码 | 这是未自定义安全配置时的入门体验；当前 JWT 模块走自定义 JSON 登录 |

项目里还有 `web`、`authorization-server`、`resource-server`。它们是其他学习模块，**当前这套 JWT 登录业务没有调用这两个 OAuth2 服务**。JWT 是 token 格式，OAuth2 是授权协议，二者不能画等号。

现代过滤器链的职责和顺序可参考 [Spring Security 官方架构文档](https://docs.spring.io/spring-security/reference/servlet/architecture.html)。

## 3 认证 从用户名密码到 JWT

### 3.1 先认识六个名字

| 名字 | 简单理解 | 当前对应 |
| --- | --- | --- |
| `Authentication` | 一张身份凭证，包含 principal、credentials 和 authorities | 认证前携带用户名密码；认证后携带 LoginUser 和权限 |
| `AuthenticationManager` | 认证入口 | 登录 Service 调用 `authenticate` |
| `ProviderManager` / `DaoAuthenticationProvider` | 常见的认证调度器和数据库用户认证组件 | 连接用户查询与密码校验，不需自己写完整认证框架 |
| `UserDetailsService` | 告诉 Spring 去哪里查用户 | `UserDetailServiceImpl.loadUserByUsername` |
| `UserDetails` | Spring 能识别的用户资料格式 | `LoginUser` |
| `SecurityContextHolder` | 当前执行线程中访问安全上下文的入口 | 后续权限判断和退出从中取得身份 |

`UserDetailsService` 负责加载用户；密码是否正确由认证组件结合 `PasswordEncoder` 判断。

### 3.2 登录流程

```mermaid
sequenceDiagram
    participant C as 客户端
    participant L as LoginController 和 LoginService
    participant A as Spring 认证组件
    participant U as UserDetailServiceImpl
    participant DB as MySQL
    participant R as Redis
    C->>L: POST /user/login 用户名和密码
    L->>A: authenticate（未认证的凭证）
    A->>U: loadUserByUsername
    U->>DB: 查询用户及权限
    DB-->>U: 用户和权限列表
    U-->>A: LoginUser
    A->>A: BCrypt 匹配密码
    A-->>L: 认证后的 Authentication
    L->>L: 生成 tokenId 和 JWT
    L->>R: 保存 login:用户ID，设置 TTL
    L-->>C: data.token
```

源码中的关键步骤：

1. `LoginController` 接收 `User`，调用 `LoginService`。
2. `LoginServiceImpl` 用用户名密码创建两参数的 `UsernamePasswordAuthenticationToken`。
3. `AuthenticationManager.authenticate()` 触发用户加载、密码校验等认证步骤。
4. `UserDetailServiceImpl` 查询 `sys_user`，再查询该用户的权限，返回 `LoginUser`。
5. 成功后 Service 取得 `authentication.getPrincipal()`，生成 tokenId 和 JWT。
6. 将 `LoginUser` 写到 Redis 的 `login:用户ID`，返回 token。

**这里没有让 `UsernamePasswordAuthenticationFilter` 接收 JSON 登录。** 当前登录由 Controller 和 Service 主动调用认证入口。

### 3.3 密码怎么保存

数据库存 BCrypt 哈希；校验用 `matches(原密码, 已存哈希)`。同一个密码多次 `encode()` 得到的哈希可能不同，不能靠重新编码后字符串相等来判断。

教程的 `{noop}` 是明文密码演示标记，适用于支持该标记的委托编码器。当前注册的是 `BCryptPasswordEncoder`，不要把 `{noop}1234` 当作当前模块的可用 BCrypt 密码。

### 3.4 JWT 保存什么

| 字段 | 当前用途 |
| --- | --- |
| `sub` | 用户 ID |
| `jti` | 本次登录的 tokenId |
| `iss` | 签发者，当前配置为 `kuiliu.com` |
| `iat` / `exp` | 签发时间和到期时间 |

当前 `JwtUtil` 使用外部配置的密钥签发 **HS256** JWT，解析时验证签名、到期时间及 issuer。`JwtProperties` 承接 `secret / issuer / ttl`；默认配置 TTL 为一小时，Redis 写入使用同一 TTL 数值。

JWT 的 payload 是可解码的数据，不是加密保险箱。当前权限来自 Redis 中的 `LoginUser`，不是靠前端提交权限，也不是每次都从 JWT 中取权限。

## 4 后续请求 恢复身份与退出

客户端当前要发送自定义请求头：

```http
token: <登录返回的JWT>
```

当前过滤器不读取标准 `Authorization: Bearer ...`；仅修改客户端写法不会自动生效。

```mermaid
flowchart TD
    A[收到请求] --> B{有 token 请求头吗}
    B -- 没有 --> C[继续过滤器链，不设置身份]
    B -- 有 --> D[解析 JWT：签名、有效期、issuer]
    D --> E[按 sub 查询 Redis 登录记录]
    E --> F{记录存在且 jti 等于 tokenId}
    F -- 是 --> G[创建包含权限的 Authentication]
    G --> H[写入 SecurityContextHolder]
    H --> I[URL 访问规则]
    C --> I
    I --> J[方法级权限检查]
    J --> K[Controller 业务]
    D -- 失败 --> X[当前代码抛普通异常，响应尚未统一]
    F -- 否 --> X
```

`JwtAuthenticationTokenFilter` 继承 `OncePerRequestFilter`，通过 `addFilterBefore` 放在用户名密码过滤器之前。无 token 时继续链路是为了让登录等匿名接口能访问；受保护接口仍会被后续规则拒绝。

当前三条状态规则：

- **重复登录**：相同用户覆盖同一个 Redis key，并更新 tokenId；旧 token 即使未到 `exp`，也会因 tokenId 不匹配而失效。
- **退出登录**：`GET /user/logout` 取得当前用户，删除 Redis key。JWT 本身没有被修改，是当前系统停止认可它。
- **STATELESS**：不使用 HTTP Session 保存安全上下文；系统仍依赖 Redis 的服务端登录状态。

## 5 授权 从 RBAC 到接口权限

认证只证明“是这个用户”；授权还要判断“这个用户能否调用这个功能”。前端隐藏按钮不能代替后端校验。

### 5.1 数据库关系

```mermaid
flowchart LR
    U[sys_user 用户] --> UR[sys_user_role 用户角色关联]
    UR --> R[sys_role 角色]
    R --> RM[sys_role_menu 角色菜单关联]
    RM --> M[sys_menu 菜单和权限标识 perms]
    M --> P[LoginUser.permissions]
    P --> A[GrantedAuthority 列表]
    A --> C[权限表达式检查]
```

一个角色可以关联多个权限，一个用户也可以关联多个角色。`MenuMapper.selectPermsByUserId` 通过 XML SQL 取得 `distinct sm.perms`，筛选启用的角色和菜单。当前查询没有把 `role_key` 自动转成 `ROLE_...` 权限。

`LoginUser.getAuthorities()` 把字符串变成 `SimpleGrantedAuthority`。登录时查到的权限会随登录对象缓存，数据库改权限后，现有缓存不会自动同步。

### 5.2 当前接口怎么保护

`SecurityConfig` 的规则：

```text
/user/login  → anonymous()：只允许匿名身份
其他请求     → authenticated()：必须有已认证身份
```

`anonymous()` 与 `permitAll()` 不同：后者允许匿名和已认证用户；前者只允许匿名身份。登录时不要附带旧 token，JWT 过滤器仍可能先处理它。

方法权限通过 `@EnableMethodSecurity` 开启。当前有两个例子：

```java
@PreAuthorize("hasAuthority('sys:devops:list')")
// GET /hello

@PreAuthorize("@KBExpression.hasAuthority('sys:devops:list')")
// GET /hello/test
```

第二个表达式调用名为 `KBExpression` 的 Spring Bean，其实现是 `KBExpressionRoot`。它从上下文取 `LoginUser.permissions` 并检查是否包含指定字符串。

| 表达式 | 用途 | 注意 |
| --- | --- | --- |
| `hasAuthority('sys:devops:list')` | 精确匹配一个权限 | 字符串必须一致 |
| `hasAnyAuthority('a','b')` | 任意一个权限即可 | 不是要求全部拥有 |
| `hasRole('ADMIN')` | 按默认约定检查角色 | 匹配 `ROLE_ADMIN`，参数通常不写前缀 |
| `hasAnyRole('ADMIN','USER')` | 任意一个角色即可 | 同样使用默认角色前缀 |
| `@beanName.method(...)` | 调用自定义校验逻辑 | Bean 名与方法签名必须对应 |

URL 规则适合按路径集中管理，方法注解适合贴近具体功能。两者同时配置时，需要都通过。方法安全依赖 Spring 代理，同一个对象内部直接调用自己的方法时，不应假定注解会经过代理生效。参见 [官方方法安全文档](https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html)。

## 6 异常处理 别把几种处理器混在一起

| 场景 | 对应接口 | 当前情况 |
| --- | --- | --- |
| 未认证访问受保护资源 | `AuthenticationEntryPoint` | 已注册 `AuthenticationEntryPointImpl`，JSON code 为 401 |
| 已认证但权限不足 | `AccessDeniedHandler` | 已注册 `AccessDeniedHandlerImpl`，JSON code 为 403 |
| 表单认证过滤器登录成功 | `AuthenticationSuccessHandler` | 教程扩展知识；当前自定义登录 Service 不自动走它 |
| 表单认证过滤器登录失败 | `AuthenticationFailureHandler` | 教程扩展知识；当前自定义登录 Service 不自动走它 |
| Security 登出流程成功 | `LogoutSuccessHandler` | 教程末节主题；当前退出由 Controller 删除 Redis 实现 |

`ExceptionTranslationFilter` 处理它所包围的下游链路中的认证、访问拒绝异常，不能理解为“全项目异常总入口”。当前 JWT 过滤器提前抛出的普通 `RuntimeException`，以及自定义登录接口中的异常，都需要核对各自处理路径。

**当前还存在 HTTP 状态与 JSON code 不一致的风险。** 两个处理器设置了响应体的 code，但没有调用 `response.setStatus(401/403)`；`WebUtils` 只是保留已有 HTTP 状态，因此可能仍返回 HTTP 200。排查时同时看状态行和响应体。

## 7 CORS 和 CSRF 分别解决什么

### 7.1 CORS 解决浏览器跨源访问

协议、主机、端口任一不同就是不同源。浏览器发送跨源请求时，自定义 `token` 请求头可能触发 OPTIONS 预检。

当前由两部分配合：`CorsConfig` 定义允许来源、方法、请求头，`SecurityConfig.cors(...)` 将跨域处理接入安全链。当前规则允许所有来源模式、GET/POST/DELETE/PUT、任意请求头和凭据，预检缓存 3600 秒。

跨域通过后仍要认证和授权。Postman 或命令行调用成功，不能证明浏览器 CORS 配置正确。实际部署时应根据真实前端来源收紧规则。

### 7.2 CSRF 关注浏览器自动携带的身份凭据

CSRF 是攻击者诱导用户浏览器向目标站点发请求，利用浏览器自动携带的凭据执行操作。Spring Security 默认对非安全 HTTP 方法提供 CSRF 防护。参见 [官方 CSRF 文档](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)。

教程将“前后端分离 + token”概括为无需担心 CSRF，需要补上条件：**当认证仅依赖前端主动附加的请求头，且没有 Cookie 等自动认证路径时，风险模型才不同于 Cookie 会话。** 使用 JWT、关闭 Session、前后端分离，本身都不能直接推出无需 CSRF 防护。

当前配置关闭 CSRF，当前客户端约定主动发送 `token` 请求头；如果将来改为 Cookie 携带认证，应重新设计防护。CSRF token 和登录 JWT 是不同用途的 token。

## 8 下次怎么跟做

### 8.1 准备环境

1. 打开根 Maven 项目，确认 Java 17、Maven 和实际依赖兼容性。
2. 启动 MySQL 与 Redis。当前 JWT 应用端口为 **8089**，Redis 配置端口为 **6389**；完整连接信息看模块的 `application.properties`。
3. 准备测试数据库、用户、角色、菜单和关联数据。`RBAC_DDL.sql` 含 `DROP TABLE`，只在可重建的学习库中确认后导入；它没有提供登录所需的完整测试数据。
4. 用 BCrypt 生成测试密码哈希，写入 `sys_user.password`。让测试用户经关联表获得 `sys:devops:list`，并确认角色和菜单为启用状态。
5. 配置 `security.jwt.secret` 的外部值，读取配置文件中的实际环境变量映射；密钥应为 Base64 编码、解码后至少 32 字节的随机数据。确认 issuer 和 ttl。
6. 从 IDE 运行 `TokenDemoApplication`，或在根目录执行：

```powershell
mvn -pl JWT_Token_Demo spring-boot:run
```

这是操作步骤，不表示本次已经启动成功；本次工作仅整理文档和核对源码。

### 8.2 跑一遍最小闭环

下面命令使用现有测试账户。登录前将占位值替换为学习库中的账户信息，不要带旧 token。

```powershell
$baseUrl = 'http://localhost:8089'
$loginBody = @{
    userName = '<测试用户名>'
    password = '<测试密码>'
} | ConvertTo-Json

$login = Invoke-RestMethod -Method Post -Uri "$baseUrl/user/login" `
    -ContentType 'application/json' -Body $loginBody
$token = $login.data.token

Invoke-RestMethod -Uri "$baseUrl/hello" -Headers @{ token = $token }
Invoke-RestMethod -Uri "$baseUrl/hello/test" -Headers @{ token = $token }
Invoke-RestMethod -Uri "$baseUrl/user/logout" -Headers @{ token = $token }
```

| 检查 | 预期业务行为 | 当前实现要留意 |
| --- | --- | --- |
| 不带 token 访问 `/hello` | 拒绝，未认证 | 检查 JSON code 和实际 HTTP 状态 |
| 正确账户登录 | 获得 `data.token` | Redis 出现 `login:用户ID` 并有 TTL |
| 有权限时访问 `/hello` | 返回 `hello` | 权限必须精确为 `sys:devops:list` |
| 有权限时访问 `/hello/test` | 返回 `hello2` | 走自定义 Bean 表达式 |
| 没有所需权限 | 拒绝，权限不足 | 改权限后需重新登录刷新缓存 |
| 同一账户再次登录 | 新 token 可用，旧 token 被拒绝 | 当前失效路径抛普通异常，未统一成 401 |
| 退出后复用 token | 被拒绝 | 同样存在异常响应未统一的问题 |
| 篡改或过期 token | 被拒绝 | 不要把当前普通异常响应当作规范接口设计 |

若只检查 JWT 工具单元测试，可在根目录执行：

```powershell
mvn -pl JWT_Token_Demo -Dtest=JwtUtilTest test
```

现有测试覆盖 claims、密钥格式与长度、异密钥签名拒绝、HS256 和 TTL 上限；它们不能代替数据库、Redis、登录和授权联调。本次未执行这些测试。

## 9 查代码速查表

以下路径都相对于 `JWT_Token_Demo/`；Java 简写路径相对于 `src/main/java/com/kuiliu/security/token/demo/`。

| 想看什么 | 文件位置 |
| --- | --- |
| 所有安全规则如何接起来 | [SecurityConfig](../JWT_Token_Demo/src/main/java/com/kuiliu/security/token/demo/config/SecurityConfig.java) |
| 登录和退出入口 | [LoginController](../JWT_Token_Demo/src/main/java/com/kuiliu/security/token/demo/controller/LoginController.java) |
| 认证后如何发 token 和写缓存 | [LoginServiceImpl](../JWT_Token_Demo/src/main/java/com/kuiliu/security/token/demo/service/impl/LoginServiceImpl.java) |
| 怎么查用户与权限 | [UserDetailServiceImpl](../JWT_Token_Demo/src/main/java/com/kuiliu/security/token/demo/service/impl/UserDetailServiceImpl.java) |
| 用户怎样适配 Spring 的接口 | [LoginUser](../JWT_Token_Demo/src/main/java/com/kuiliu/security/token/demo/domain/LoginUser.java) |
| 每次请求怎样恢复身份 | [JwtAuthenticationTokenFilter](../JWT_Token_Demo/src/main/java/com/kuiliu/security/token/demo/filter/JwtAuthenticationTokenFilter.java) |
| JWT 签发和验证 | [JwtUtil](../JWT_Token_Demo/src/main/java/com/kuiliu/security/token/demo/utils/JwtUtil.java)、[JwtProperties](../JWT_Token_Demo/src/main/java/com/kuiliu/security/token/demo/config/JwtProperties.java) |
| 缓存如何读写 | `config/RedisConfig.java`、`utils/RedisCache.java`、`utils/FastJsonRedisSerializer.java`、`utils/Constant.java` |
| 用户表映射和查询 | `domain/User.java`、`mapper/UserMapper.java` |
| 权限 SQL 和表结构 | [SysMenuMapper.xml](../JWT_Token_Demo/src/main/resources/mapper/SysMenuMapper.xml)、[RBAC_DDL.sql](../JWT_Token_Demo/SQL/RBAC_DDL.sql)、`SQL/Search_authorities.sql` |
| 两种方法授权示例 | [HelloController](../JWT_Token_Demo/src/main/java/com/kuiliu/security/token/demo/controller/HelloController.java)、`authorityExpression/KBExpressionRoot.java` |
| 未认证和权限不足响应 | `exceptionHandler/AuthenticationEntryPointImpl.java`、`exceptionHandler/AccessDeniedHandlerImpl.java`、`utils/WebUtils.java` |
| JSON 返回格式 | `domain/ResponseResult.java` |
| 跨域 | `config/CorsConfig.java` |
| 扫描和运行配置 | `TokenDemoApplication.java`、`src/main/resources/application.properties` |

## 10 常见卡点与当前未完成事项

| 现象 | 优先检查 |
| --- | --- |
| 登录接口也被拦截 | 是否带旧 token；`anonymous()` 是否遇到已认证身份；JWT 过滤器是否先报错 |
| 用户存在但密码不对 | BCrypt 哈希、PasswordEncoder 类型、请求字段是否是 `userName` |
| 登录成功但请求仍未认证 | 是否传 `token` 请求头；Redis key、TTL、jti；JWT 密钥和 issuer |
| 已登录却无权限 | SQL 查出的 perms、角色菜单状态、缓存是否已刷新、注解字符串 |
| `hasRole` 一直失败 | authorities 是否真的含 `ROLE_...`；当前 SQL 主要返回 perms |
| 浏览器失败但命令行成功 | 预检、允许来源、方法、请求头及 Security CORS 接入 |
| JSON 写 401/403 但前端认为成功 | 实际 HTTP 状态没有正确设置 |
| 失效 token 返回非预期错误 | 过滤器抛了普通异常，未接统一响应 |

当前值得记住的边界：

- `LoginUser` 的启用、锁定和过期方法固定返回 `true`，尚未按用户表状态实现校验。
- 未找到用户时抛的是普通 `RuntimeException`，异常类型和登录失败响应仍需规范化。
- 权限在登录时加载；要实时回收权限，需要另行设计缓存更新或失效机制。
- 自定义权限 Bean 直接把 principal 转成 `LoginUser`，依赖当前身份类型约定。
- 退出当前使用 GET；后续设计应改用适当的状态变更方法，例如 POST，并与 CSRF 方案配合。
- 原有 [Summary --Spring Security Setup.md](../JWT_Token_Demo/Study_Summary/Summary%20--Spring%20Security%20Setup.md) 是历史笔记，其中模块旧名称、密钥硬编码、异常响应和测试情况有过时描述；当前状态以源码及本指南为准。

## 11 原教程章节覆盖索引

| 原文章节 | 本指南对应位置 |
| --- | --- |
| 简介 | 第 1 节，认证与授权 |
| 1 快速入门、准备工作、引入 Security | 第 2 节的默认行为，第 8 节环境与运行 |
| 2.1 登录校验流程 | 第 3、4 节 |
| 2.2 完整过滤器流程、认证原理 | 第 2、3、4、6 节 |
| 2.3 思路、依赖、数据库校验、密码、登录、过滤器、退出、配置 | 第 3、4、8、9 节 |
| 3 授权、方法注解、权限封装、RBAC 和数据库查询 | 第 5 节 |
| 4 自定义失败处理 | 第 6 节 |
| 5 跨域 | 第 7.1 节 |
| 6.1 其他权限校验方法 | 第 5.2 节表达式对照表 |
| 6.2 自定义权限校验 | 第 5.2 节 KBExpression 示例 |
| 6.3 基于配置的权限控制 | 第 5.2 节 URL 与方法规则 |
| 6.4 CSRF | 第 7.2 节，补充适用条件 |
| 6.5 认证成功处理器 | 第 6 节 |
| 6.6 认证失败处理器 | 第 6 节 |
| 6.7 登出成功处理器 | 第 6 节；原文该末节仅列标题，本文补充接口定位 |

复习完成后，试着不看代码回答：谁查用户、谁比较密码、谁发 JWT、谁恢复身份、谁检查权限、退出为什么生效。能顺着这六个问题讲清楚，就掌握了本次学习的主线。
