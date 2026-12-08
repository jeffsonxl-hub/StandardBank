# Stage ③：同步风控调用回顾

本阶段实现：**转账服务先同步调用风控；只有明确允许，才进入数据库事务扣款。风控拒绝或不可用时，不扣款。**

以下依据当前代码和学习记录整理；运行结果依据用户反馈，未重新测试。当前源码已包含⑤的服务 JWT，本文只解释③的调用与事务逻辑，代码节选省略后续认证部分，不能直接替换当前完整文件。

## 1. 一张图回忆执行顺序

```mermaid
sequenceDiagram
    participant U as 调用方
    participant T as transfer-service :8081
    participant R as risk-service :8082
    participant DB as PostgreSQL
    U->>T: POST /api/transfers
    T->>T: 查询幂等记录、检查请求
    Note over T: 已完成的同参数请求直接重放结果
    T->>R: POST /internal/risk/check
    alt 明确允许
        R-->>T: 200，allowed=true
        T->>DB: 开启事务、再次查幂等、锁账户
        T->>DB: 校验归属和余额，写转账并更新余额
        DB-->>T: 提交成功
        T-->>U: 201，转账成功
    else 业务拒绝
        R-->>T: 200，allowed=false + reasonCode
        T-->>U: 422，不进入扣款事务
    else 调用故障或响应无效
        Note over T,R: 连接失败、读取超时、非成功状态等
        T-->>U: 503，不进入扣款事务
    end
```

关键边界：**HTTP 等待发生在账户事务之前，等待风控时不持有账户行锁。** 内部调用直接访问风控，当前没有经 Kong 转发。

## 2. 实施步骤与代码位置

| 步骤 | 我们做了什么 | 关键位置 |
|---|---|---|
| ① 建模块 | 创建 risk-service，加入根 Maven modules | `services/risk-service/pom.xml`、根 `pom.xml` |
| ② 定契约 | 请求包含收款账户、金额、币种；响应包含是否允许和原因 | 两个服务各自的 `risk/RiskCheckRequest`、`RiskCheckResponse`；风控端类在根包 |
| ③ 写规则 | 单笔金额上限、收款账户黑名单 | `risk-service/.../risk/RiskCheckController.java` |
| ④ 接客户端 | RestClient 发起同步 POST，设置连接/读取超时 | `transfer-service/.../transfer/risk/RiskClient.java` |
| ⑤ 调整事务 | 先风控，后 TransactionTemplate；事务内再次查幂等并锁账户 | `transfer-service/.../transfer/transfer/TransferService.java` |
| ⑥ 验证结果 | 超限、黑名单、服务停机时检查响应和余额 | 真实 HTTP 手动联调 |

以上 Java 路径的 `...` 表示 `src/main/java/com/example/banking`。

## 3. 风控服务：接口与规则

### 请求校验

```java
public record RiskCheckRequest(
        @NotNull UUID toAccountId,
        @NotNull @DecimalMin("0.01")
        @Digits(integer = 16, fraction = 2) BigDecimal amount,
        @NotNull @Pattern(regexp = "CNY") String currency
) {}
```

请求示例：

```json
{
  "toAccountId": "00000000-0000-0000-0000-000000000002",
  "amount": 100.00,
  "currency": "CNY"
}
```

### 关键规则代码

```java
private static final BigDecimal SINGLE_TRANSFER_LIMIT =
        new BigDecimal("5000.00");

private static final Set<UUID> BLOCKED_ACCOUNTS = Set.of(
        UUID.fromString("00000000-0000-0000-0000-000000000999")
);

@PostMapping("/check") // 类上的路径：@RequestMapping("/internal/risk")
public RiskCheckResponse check(@Valid @RequestBody RiskCheckRequest request) {
    if (BLOCKED_ACCOUNTS.contains(request.toAccountId())) {
        return new RiskCheckResponse(false, "RECIPIENT_BLOCKED");
    }
    if (request.amount().compareTo(SINGLE_TRANSFER_LIMIT) > 0) {
        return new RiskCheckResponse(false, "SINGLE_TRANSFER_LIMIT_EXCEEDED");
    }
    return new RiskCheckResponse(true, "APPROVED");
}
```

- 黑名单优先于金额上限；金额**大于** 5000 才拒绝，等于 5000 可通过此规则。
- `@Valid` 触发请求校验；参数不合法返回 400。
- 业务拒绝仍返回 HTTP 200，响应正文如 `{"allowed":false,"reasonCode":"RECIPIENT_BLOCKED"}`，表示“风控判断成功，结论是拒绝”。
- 风控模块没有自己的数据库；黑名单是内存中的固定集合，不是完整银行风控引擎。

## 4. 转账客户端：调用、超时和错误映射

### 创建 RestClient

```java
// 构造参数：@Value("${risk.base-url}") String baseUrl
var requestFactory = new SimpleClientHttpRequestFactory();
requestFactory.setConnectTimeout(1000);
requestFactory.setReadTimeout(2000);

this.restClient = RestClient.builder()
        .baseUrl(baseUrl)
        .requestFactory(requestFactory)
        .build();
```

| 配置 | 含义 |
|---|---|
| Connect timeout：1000 ms | 限制建立连接的等待时间 |
| Read timeout：2000 ms | 限制读取响应时的等待时间 |

这不是严格的“整个调用最多 3 秒”，也不是数据库事务超时。本阶段没有添加 HTTP 自动重试或熔断器。

### 同步调用与失败关闭

```java
RiskCheckResponse response;
try {
    response = restClient.post()
            .uri("/internal/risk/check")
            .contentType(MediaType.APPLICATION_JSON)
            .body(new RiskCheckRequest(toAccountId, amount, currency))
            .retrieve()
            .body(RiskCheckResponse.class);
} catch (RestClientException ex) {
    throw new ResponseStatusException(
            HttpStatus.SERVICE_UNAVAILABLE, "Risk service call failed", ex);
}

if (response == null || response.allowed() == null) {
    throw new ResponseStatusException(
            HttpStatus.SERVICE_UNAVAILABLE, "Invalid risk check response");
}
if (!response.allowed()) {
    throw new ResponseStatusException(422, "Transfer rejected by risk check", null);
}
```

以上是③核心逻辑的节选；当前代码在此基础上增加了⑤的服务令牌获取、Bearer 请求头和认证异常处理。

**客户端响应字段使用 `Boolean allowed`，不是 `boolean`。** 缺少字段时可以得到 null 并认定响应无效，避免把无效响应混同于明确拒绝。只有明确的 true 才继续转账。

| 风控结果 | 转账接口行为 | 是否进入扣款事务 |
|---|---|---|
| `allowed=true` | 继续账户与余额检查，成功后返回 201 | 是 |
| `allowed=false` | 返回 422 | 否 |
| 响应为空或缺少 allowed | 返回 503 | 否 |
| 调用异常、HTTP 错误、超时 | 返回 503 | 否 |

当前客户端没有把 reasonCode 原样返回给转账调用方，而是统一返回风控拒绝提示。

## 5. 转账事务：先远程检查，再锁账户

```java
// 构造函数内创建事务模板。
this.transactionTemplate = new TransactionTemplate(transactionManager);
this.transactionTemplate.setIsolationLevel(
        TransactionDefinition.ISOLATION_READ_COMMITTED);

// transfer(...) 内：先查询已完成记录，命中则校验参数后重放。
// 新请求先做本地校验，再调用风控：
riskClient.checkAllowed(
        request.toAccountId(), request.amount(), request.currency());

// 只有风控通过，才进入数据库事务：
return transactionTemplate.execute(status ->
        executeTransfer(initiatorSub, idempotencyKey, request));
```

事务内顺序：

```text
再次查询幂等记录
  → 锁定双方账户
  → 检查账户归属
  → 写入转账记录，并处理幂等冲突
  → 校验账户状态、币种与余额
  → 更新双方余额
  → 提交事务
```

**为什么事务内再查一次幂等？** 远程调用期间，另一个相同请求可能已经提交，需要再次处理重放或唯一键冲突。

**为什么使用 TransactionTemplate？** `executeTransfer` 是同类内部调用的 private 方法，单独给它加 `@Transactional` 不会经过 Spring 的事务代理。模板明确界定事务范围，也避免把前面的远程等待包进去。

## 6. 关键配置与运行方式

```yaml
# risk-service/src/main/resources/application.yaml：③相关配置
server:
  address: 127.0.0.1
  port: 8082
spring:
  application:
    name: risk-service
```

```yaml
# transfer-service/src/main/resources/application.yaml：默认地址
risk:
  base-url: ${RISK_BASE_URL:http://localhost:8082}
```

```yaml
# transfer-service/src/main/resources/application-local.yaml：本地覆盖
server:
  address: 127.0.0.1
risk:
  base-url: http://localhost:8082
```

**本地 Profile 中存在显式地址覆盖。** 如需换地址，要同时检查激活的 Profile，不能只看主配置中的 RISK_BASE_URL。

③所需风控依赖：`spring-boot-starter-webmvc`、`spring-boot-starter-validation`、`spring-boot-starter-actuator`；后来增加的 OAuth2 Resource Server 属于⑤。

本阶段在 Windows 本地运行 Java 服务，项目根目录分别启动：

```powershell
mvn -pl services/risk-service spring-boot:run
mvn -pl services/transfer-service "-Dspring-boot.run.profiles=local" spring-boot:run
```

这是③的运行方式。当前项目已接入⑤认证、⑦容器化，不能直接用无令牌请求复现全部旧练习；认证配置及容器网络分别见对应阶段复盘。

## 7. 验证结果与快速记忆

| 验证 | 记录结果 |
|---|---|
| 转账金额超过 5000 | 用户确认真实 HTTP 返回 422，余额不变 |
| 收款账户命中固定黑名单 | 用户报告规则验证通过 |
| 停止 risk-service 后转账 | 用户确认返回 503，余额不变 |
| 读取超时 | 已配置 2 秒；尚未独立模拟验证 |

停机可能立即连接失败，**不能用停机测试代替读取超时测试**。转账 Service 集成测试中风控是 mock，测试通过也不能证明真实 HTTP 超时、网络或序列化正确。

快速自测四个问题：

1. 风控拒绝和风控故障分别返回什么？——转账端 422 / 503。
2. 等待风控时账户有没有被锁？——本实现尚未进入账户事务。
3. 风控允许是否等于一定转账成功？——不等于，后续仍要检查账户归属、状态、币种和余额。
4. 是否必须经 Kong 调用另一个微服务？——不必，本阶段是 RestClient 直接同步调用风控。
