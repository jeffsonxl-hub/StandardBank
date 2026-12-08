# Stage ②：转账功能回顾

本阶段实现：**两个账户之间转账；余额不足不扣款；重复请求不重复扣款；失败时余额和转账记录一起回滚。**

代码依据当前仓库核对，验证结果依据学习记录，未重新执行测试。本文只回顾②：③风控、④Outbox、⑤JWT 和⑦容器化不在本阶段范围。当前源码已包含这些后续功能，下方为关键节选或明确标注的流程示意，不是完整替换代码。

## 1. 一张图回忆流程

```mermaid
flowchart TD
    A[POST /api/transfers] --> B[Controller：校验请求与幂等键]
    B --> C{该用户的幂等记录已存在？}
    C -->|是| D{请求参数一致？}
    D -->|是| E[返回原结果 200，不再扣款]
    D -->|否| F[409 幂等键冲突]
    C -->|否| G[进入数据库事务]
    G --> H[再次查幂等，按 ID 顺序锁双方账户]
    H --> I[检查归属，尝试写转账记录]
    I --> J[检查状态、币种和余额]
    J --> K[扣付款账户，增加收款账户余额]
    K --> L[一起提交，返回 201]
    I -->|异常| R[事务回滚，余额与记录均不保留本次修改]
    J -->|异常| R
    K -->|异常| R
```

事务内插入记录遇到幂等唯一键冲突时，读取已提交记录并校验参数后重放，不继续扣款；图中省略这条并发分支以突出主流程。

## 2. 实施步骤与文件

| 步骤 | 做了什么 | 关键文件 |
|---|---|---|
| ① 建模块 | transfer-service、JDBC、数据库迁移和参数校验 | `pom.xml`、`application.yaml` |
| ② 建账户 | 账户表、Alice/Bob 两个预置账户 | `V1__create_account.sql`、`V2__insert_demo_accounts.sql` |
| ③ 查余额 | 账户/余额查询，方便核对转账前后结果 | `account/AccountController.java`、`AccountRepository.java` |
| ④ 建记录 | 转账表、按用户隔离的幂等唯一键 | `V3__create_transfer_record.sql` |
| ⑤ 写业务 | 锁账户、校验、写记录、更新余额 | `transfer/TransferService.java`、两个 Repository |
| ⑥ 接 HTTP | 请求校验、Idempotency-Key、201/200 区分 | `TransferController.java`、`TransferRequest.java`、`TransferResult.java` |
| ⑦ 验证 | Service 集成测试、真实 HTTP 转账与重放 | `TransferServiceIntegrationTest.java`、手动请求 |

迁移目录：`services/transfer-service/src/main/resources/db/migration/`。
Java 根目录：`services/transfer-service/src/main/java/com/example/banking/transfer/`。

## 3. 数据模型：金额与幂等约束

账户表核心字段：

```sql
id UUID PRIMARY KEY,
owner_sub VARCHAR(255) NOT NULL,
currency VARCHAR(3) NOT NULL CHECK (currency = 'CNY'),
balance NUMERIC(18, 2) NOT NULL CHECK (balance >= 0),
status VARCHAR(16) NOT NULL CHECK (status IN ('ACTIVE', 'FROZEN'))
```

| 预置账户 | 账户 ID 末尾 | V2 初始余额 | ②预置 owner_sub |
|---|---|---:|---|
| Alice | `...0001` | 1000.00 CNY | `11111111-1111-1111-1111-111111111111` |
| Bob | `...0002` | 500.00 CNY | `22222222-2222-2222-2222-222222222222` |

这是迁移中的初始数据，不代表现在的余额；后续练习已发生真实转账，⑤也将身份关联到实际用户。

转账表的关键约束：

```sql
CONSTRAINT ck_transfer_positive_amount CHECK (amount > 0),
CONSTRAINT ck_transfer_different_accounts
    CHECK (from_account_id <> to_account_id),
CONSTRAINT uk_transfer_initiator_key
    UNIQUE (initiator_sub, idempotency_key)
```

**金额：Java 使用 BigDecimal，数据库使用 NUMERIC(18,2)，避免浮点金额误差。** 幂等范围是“发起用户 + 幂等键”，不同用户不会因使用同一个 key 而共享结果。

## 4. HTTP 入口：校验与返回状态

```java
public record TransferRequest(
        @NotNull UUID fromAccountId,
        @NotNull UUID toAccountId,
        @NotNull @DecimalMin("0.01")
        @Digits(integer = 16, fraction = 2) BigDecimal amount,
        @NotNull @Pattern(regexp = "CNY") String currency
) {}
```

Controller 通过 `@Valid @RequestBody` 触发正文校验；幂等键单独校验：

```java
// 参数：@RequestHeader("Idempotency-Key") String idempotencyKey
if (idempotencyKey.isBlank() || idempotencyKey.length() > 64) {
    throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Idempotency-Key must contain 1 to 64 characters");
}

// result 来自 transferService.transfer(initiatorSub, idempotencyKey, request)
HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
return ResponseEntity.status(status).body(result.response());
```

```java
public record TransferResult(TransferResponse response, boolean created) {}
```

**②使用仅限 local Profile 的固定 Alice 测试身份，并没有实现登录认证。** 当前 Controller 的 `@AuthenticationPrincipal Jwt` / `jwt.getSubject()` 是⑤增加的，不能把当前认证代码算作②的实现，也不能从请求正文任意接收用户身份。

| 结果 | HTTP 状态 |
|---|---:|
| 首次转账成功 | 201 |
| 同参数、同用户、同幂等键重放 | 200，原 transferId |
| 同幂等键换参数 | 409 |
| 参数错误、同账户转账 | 400 |
| 来源账户不属于发起人 | 403 |
| 账户不存在 | 404 |
| 余额不足、账户非 ACTIVE、币种不匹配 | 422 |

## 5. 锁账户与原子更新

`AccountRepository.lockAccounts()`：

```sql
SELECT id, owner_sub, currency, balance, status
FROM account
WHERE id IN (?, ?)
ORDER BY id
FOR UPDATE;
```

- `FOR UPDATE` 在事务内锁定账户行，避免多个转账同时按旧余额更新。
- `ORDER BY id` 让双方账户按一致顺序锁定，降低相反方向转账的死锁风险，不等于排除所有死锁。
- 查询、校验和余额更新必须处于同一事务；不能查完后释放锁，再另行扣款。

业务校验与更新的关键节选：

```java
if (!from.ownerSub().equals(initiatorSub)) {
    throw new ResponseStatusException(HttpStatus.FORBIDDEN,
            "Source account does not belong to the initiator");
}
if (from.balance().compareTo(request.amount()) < 0) {
    throw new ResponseStatusException(422, "Insufficient balance", null);
}

accountRepository.updateBalance(
        from.id(), from.balance().subtract(request.amount()));
accountRepository.updateBalance(
        to.id(), to.balance().add(request.amount()));
```

实际代码还检查双方存在、账户 ACTIVE、币种一致及收款余额上限。Repository 的更新语句：

```sql
UPDATE account SET balance = ? WHERE id = ?;
```

**事务需要覆盖：锁账户 → 校验归属 → 写转账记录 → 校验余额 → 双方余额更新。** 当前代码用 TransactionTemplate 显式控制事务，这是③为了将远程风控放到事务外而做的调整；②要掌握的是数据库操作整体提交或整体回滚。

## 6. 幂等处理：不能只靠“先查一下”

### 查询已有请求

```sql
SELECT id, from_account_id, to_account_id, amount, currency, created_at
FROM transfer_record
WHERE initiator_sub = ? AND idempotency_key = ?;
```

先查可以快速返回历史结果，但两个并发请求都可能查不到，所以还要依靠数据库唯一约束。

### 插入时处理竞争

```sql
INSERT INTO transfer_record
    (id, initiator_sub, idempotency_key,
     from_account_id, to_account_id, amount, currency)
VALUES (?, ?, ?, ?, ?, ?, ?)
ON CONFLICT ON CONSTRAINT uk_transfer_initiator_key DO NOTHING
RETURNING id, from_account_id, to_account_id, amount, currency, created_at;
```

```java
var inserted = transferRepository.insertIfAbsent(
        UUID.randomUUID(), initiatorSub, idempotencyKey, request);

if (inserted.isEmpty()) {
    StoredTransfer stored = transferRepository
            .findByIdempotencyKey(initiatorSub, idempotencyKey)
            .orElseThrow(() -> new IllegalStateException(
                    "Conflicting transfer record not found"));
    return new TransferResult(replay(stored, request), false);
}
```

`RETURNING` 有记录表示本次成功插入；为空表示幂等键竞争失败，需要读取原结果，不能继续扣款。

### 重放前比对参数

```java
boolean sameRequest =
        stored.fromAccountId().equals(request.fromAccountId())
        && stored.toAccountId().equals(request.toAccountId())
        && stored.amount().compareTo(request.amount()) == 0
        && stored.currency().equals(request.currency());

if (!sameRequest) {
    throw new ResponseStatusException(HttpStatus.CONFLICT,
            "Idempotency key was already used for another request");
}
return toResponse(stored);
```

使用 `BigDecimal.compareTo` 比较金额数值，避免 `10.0` 与 `10.00` 因 scale 不同而被误判为不同金额。

**余额不足时不需要手动 DELETE 转账记录。** 即使事务中先插入了记录，后续抛出运行时异常也会一起回滚；该失败请求不会留下已成功处理的幂等记录。事务外额外清理反而容易破坏一致性。

## 7. 关键依赖与配置

②依赖：`spring-boot-starter-webmvc`、`spring-boot-starter-jdbc`、PostgreSQL 驱动、`spring-boot-starter-flyway`、`flyway-database-postgresql`、`spring-boot-starter-validation`、`spring-boot-starter-actuator` 和测试 starter。

```yaml
# application.yaml：本地开发相关配置节选，不包含后续 MQ/JWT。
server:
  port: 8081
spring:
  application:
    name: transfer-service
  datasource:
    url: jdbc:postgresql://localhost:15432/transfer_db
    username: transfer_app
    password: ${TRANSFER_DB_PASSWORD}
  mvc:
    problemdetails:
      enabled: true
```

```yaml
# application-local.yaml：限制本地监听地址。
server:
  address: 127.0.0.1
```

文档省略源码中的密码默认值，使用环境变量。Flyway 从 `db/migration` 依次执行 V1、V2、V3，已应用迁移不要为修改数据而反复改写；新增变更使用新的迁移版本。

②本地运行方式：

```powershell
mvn -pl services/transfer-service "-Dspring-boot.run.profiles=local" spring-boot:run
```

HTTP 示例：

```http
POST /api/transfers
Content-Type: application/json
Idempotency-Key: stage-two-demo-001

{
  "fromAccountId": "00000000-0000-0000-0000-000000000001",
  "toAccountId": "00000000-0000-0000-0000-000000000002",
  "amount": 10.00,
  "currency": "CNY"
}
```

首次 201、相同请求重放 200，transferId 相同，余额只变化一次。当前系统已接入⑤认证，实际调用需要有效用户令牌；不能把上面的②历史请求当作当前可匿名调用的接口。

## 8. 验证结果与复习要点

| 验证 | 学习记录 |
|---|---|
| 成功转账、重复请求不重复扣款 | Service 集成测试和 HTTP 联调已由用户报告通过 |
| 余额不足拒绝、失败时转账记录回滚 | Service 集成测试已报告通过 |
| 同幂等键更换参数 | 测试及 HTTP 409、余额不变已报告通过 |
| 不能从他人账户转账 | Service 测试通过；⑤又验证了真实用户授权 |
| HTTP 金额为零、余额不足状态码 | ②当时用户选择跳过，不能记为该轮 HTTP 已验证 |
| 并发转账、扣款后入账失败的独立故障注入 | ②未明确独立验证，不能仅凭代码宣称已通过 |

常用核对：`GET /api/accounts/{id}/balance`、转账响应 transferId、`transfer_record` 计数、双方余额变化。成功后金额响应使用 `BigDecimal.toPlainString()`，避免科学计数法。

最后记住：**事务保证整体一致，账户锁保护余额更新，唯一约束和参数比对保证请求幂等。Redis 不参与本阶段扣款正确性的判断；这仍是学习用账户余额模型，不是完整银行复式记账系统。**
