# Stage ④：异步通知回顾

本阶段实现：**转账成功后可靠地产生事件，由通知服务异步消费，保存到 MySQL；重复消息不重复入库，失败消息可隔离并重放。**

代码依据当前仓库核对；运行验证依据用户反馈，未重新执行测试。下方代码为关键节选。

## 1. 一张图回忆架构

```mermaid
flowchart LR
    T[transfer-service] -->|同一事务| P[(PostgreSQL\n余额、转账记录、Outbox)]
    P -->|每批最多 20 条待发布事件| O[OutboxPublisher\n每轮结束后等待 5 秒]
    O -->|发布并等待确认| E[direct exchange\nbanking.events]
    E -->|transfer.completed.v1| Q[Quorum queue\nnotification.transfer.completed.v1]
    Q --> L[监听器\nJSON 解析与校验]
    L --> S[NotificationService\n事务入库]
    S --> M[(MySQL notification\nevent_id 主键去重)]
    L -->|最终拒绝，不重新入队| D[死信交换机\nbanking.events.dlx]
    D -->|transfer.completed.v1.failed| F[死信队列\nnotification.transfer.completed.v1.dlq]
    F -.->|修复故障后，复制原事件重放| E
```

**确认顺序：**发布端收到 broker ACK 且没有消息退回后，标记 Outbox 已发布；消费端数据库提交、监听方法正常返回后，由容器 ACK。

## 2. 我们按什么步骤完成

| 步骤 | 实现内容 | 要记住的原因 |
|---|---|---|
| ① Outbox 表 | PostgreSQL 新增 `outbox_event` | 保存“需要发送的事件”，避免转账成功但事件没有留下 |
| ② 同事务写入 | 扣款、入账、转账记录、Outbox 一起提交 | 任一步失败，整个数据库事务回滚 |
| ③ RabbitMQ 拓扑 | durable direct 交换机、durable Quorum 队列、绑定 | 路由事件并保存待消费消息 |
| ④ 定时发布 | 查询待发布事件，发送、确认，再标记 | 发布失败保留待发状态，下一轮再试 |
| ⑤ 通知模块 | 创建 notification-service、MySQL 表、事件 DTO | 通知拥有自己的数据库，不跨库写业务表 |
| ⑥ 幂等入库 | `event_id` 主键 + 重复键无操作 | 同一事件重发或重放，只保留一条通知 |
| ⑦ 监听消费 | 解析 JSON、显式校验、调用事务 Service | 无效消息不入库；数据库异常不能吞掉 |
| ⑧ 失败恢复 | 有限重试、死信策略、手动重放 | 避免无限重入队，失败消息留待排查 |

## 3. 关键代码：生产端

**位置：**`services/transfer-service/src/main/`

| 文件 | 重点 |
|---|---|
| `resources/db/migration/V4__create_outbox_event.sql` | 创建 Outbox 表和待发布索引 |
| `java/com/example/banking/transfer/transfer/TransferService.java` | 同一事务里修改余额、写转账和事件 |
| `java/com/example/banking/transfer/outbox/OutboxRepository.java` | 写事件、查待发布事件、标记已发布 |
| `java/com/example/banking/transfer/outbox/OutboxPublisher.java` | 定时发布和 broker 确认 |
| `java/com/example/banking/transfer/messaging/RabbitTopologyConfig.java` | 声明业务交换机、队列和绑定 |

### Outbox 状态与唯一性

```sql
-- 关键字段与约束
id UUID PRIMARY KEY,
transfer_id UUID NOT NULL REFERENCES transfer_record(id),
event_type VARCHAR(64) NOT NULL,
payload JSONB NOT NULL,
published_at TIMESTAMPTZ,
UNIQUE (transfer_id, event_type)
```

- `published_at IS NULL`：待发布。
- `(transfer_id, event_type)` 唯一：同一转账的同类事件只保存一次。
- JSON 包含 `eventId`、`eventType`、`transferId`、`recipientSub`、`amount`、`currency`、`occurredAt`。
- `recipientSub` 使用收款账户所有者的身份；金额按字符串写入事件。

### 数据库事务边界

```java
// 风控调用在账户事务之前完成。
return transactionTemplate.execute(status -> executeTransfer(...));

// executeTransfer 内：锁账户、检查业务约束、写转账、更新双方余额。
outboxRepository.insertTransferCompleted(storedTransfer, to.ownerSub());
```

**RabbitMQ 发布不放进这段数据库事务。** 转账提交成功后，另由发布器发送事件。

### 待发布查询与状态更新

```sql
-- findPendingOutboxEvents()：只取未发布事件。
SELECT id, event_type, payload::text AS payload
FROM outbox_event
WHERE published_at IS NULL
ORDER BY created_at, id
LIMIT 20;

-- markPublished(eventId)：在发送确认通过后执行。
UPDATE outbox_event
SET published_at = CURRENT_TIMESTAMP
WHERE id = ? AND published_at IS NULL;
```

失败时不执行 UPDATE，下一轮仍能查到同一事件。重新发送必须沿用原事件 ID，不能每次生成新 ID。

### 业务交换机、队列与绑定

```java
@Configuration(proxyBeanMethods = false)
@Profile("local")
@EnableScheduling
public class RabbitTopologyConfig {
    public static final String EXCHANGE = "banking.events";
    public static final String TRANSFER_COMPLETED = "transfer.completed.v1";
    public static final String NOTIFICATION_QUEUE =
            "notification.transfer.completed.v1";

    @Bean
    public DirectExchange bankingEventsExhange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue transferNotificationsQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE).quorum().build();
    }

    @Bean
    public Binding transferCompletedBinding(
            Queue transferNotificationsQueue, DirectExchange bankingEventsExchange) {
        return BindingBuilder.bind(transferNotificationsQueue)
                .to(bankingEventsExchange).with(TRANSFER_COMPLETED);
    }
}
```

发布器的 routing key 与绑定 key 同为 `transfer.completed.v1`，direct 交换机据此精确匹配。`@EnableScheduling` 开启定时任务；拓扑配置、发布器和通知监听器都使用 `@Profile("local")`，运行时必须启用该 Profile。

### 发布与确认

```java
@Scheduled(initialDelay = 5000, fixedDelay = 5000)
public void publishPending() { /* 每批最多 20 条 */ }

// 以下为循环内的关键代码；event 是一条待发布事件。
var message = MessageBuilder.withBody(
        event.payload().getBytes(StandardCharsets.UTF_8))
        .setContentType("application/json")
        .setContentEncoding(StandardCharsets.UTF_8.name())
        .setMessageId(event.id().toString())
        .setType(event.eventType())
        .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
        .build();

var correlation = new CorrelationData(); // 每次发送尝试独立创建
rabbitTemplate.send(
        RabbitTopologyConfig.EXCHANGE, event.eventType(), message, correlation);
var confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);

if (!confirm.ack()) {
    throw new IllegalStateException("Broker rejected message: " + confirm.reason());
}
if (correlation.getReturned() != null) {
    throw new IllegalStateException("Message was returned: "
            + correlation.getReturned().getReplyText());
}
outboxRepository.markPublished(event.id());
```

上述代码在 try/catch 中：普通异常记录日志并结束本批，下一轮再试；`InterruptedException` 则恢复线程中断标记后返回。不能在 finally 中无条件标记发布成功。

```yaml
# transfer-service：spring.rabbitmq 下
publisher-confirm-type: correlated
publisher-returns: true
template:
  mandatory: true
```

**broker ACK 不代表通知已经入库。** ACK 配合 return 检查，只解决本次发布被接收且没有因无法路由而退回的问题。

## 4. 关键代码：消费端

**位置：**`services/notification-service/src/main/`

| 文件                                                                               | 重点                          |
| -------------------------------------------------------------------------------- | --------------------------- |
| `resources/db/migration/V1__create_notfication.sql`                              | MySQL 通知表；保留实际文件名           |
| `java/com/example/banking/notification/message/TransferCompletedEvent.java`      | 事件契约与 Jakarta Validation 注解 |
| `java/com/example/banking/notification/message/TransferCompletedListener.java`   | 显式反序列化和校验                   |
| `java/com/example/banking/notification/notification/NotificationService.java`    | 事务边界                        |
| `java/com/example/banking/notification/notification/NotificationRepository.java` | 幂等 INSERT                   |

### 监听器 → 事务 Service → 数据库

```java
@RabbitListener(queues = "notification.transfer.completed.v1")
public void onMessage(Message message) {
    TransferCompletedEvent event;
    try {
        event = objectMapper.readValue(
                message.getBody(), TransferCompletedEvent.class);
    } catch (JacksonException ex) {
        throw new AmqpRejectAndDontRequeueException("Invalid message body", ex);
    }

    if (event == null || !validator.validate(event).isEmpty()) {
        throw new AmqpRejectAndDontRequeueException(
                "Transfer event violates the message contract");
    }
    notificationService.handleTransferCompleted(event);
}
```

使用 Jackson 3 的 `tools.jackson.databind.ObjectMapper` 与 `tools.jackson.core.JacksonException`。拒绝异常表达“不重新入队”；启用统一重试后，无效事件也可能被重复检查，最终再由容器拒绝。数据库异常不在这里捕获。

校验包括：ID 和时间非空、事件类型正确、收件人非空且不超过 255 字符、金额至少 0.01 且符合 18,2 精度、币种为 CNY。**只有注解还不够，监听器需要显式执行校验。**

```java
public record TransferCompletedEvent(
        @NotNull UUID eventId,
        @NotNull @Pattern(regexp = "transfer[.]completed[.]v1") String eventType,
        @NotNull UUID transferId,
        @NotBlank @Size(max = 255) String recipientSub,
        @NotNull @DecimalMin("0.01")
        @Digits(integer = 16, fraction = 2) BigDecimal amount,
        @NotNull @Pattern(regexp = "CNY") String currency,
        @NotNull Instant occurredAt
) {}
```

```java
@Transactional
public void handleTransferCompleted(TransferCompletedEvent event) {
    notificationRepository.insertIfAbsent(event);
}
```

```sql
-- notification.event_id 为主键；重复事件不修改原记录。
INSERT INTO notification
    (event_id, transfer_id, recipient_sub, amount, currency, occurred_at)
VALUES (?, ?, ?, ?, ?, ?)
ON DUPLICATE KEY UPDATE event_id = event_id;
```

监听器调用独立的事务 Service，数据库提交完成后才正常返回；数据库异常向外传播，不捕获后假装成功。事件时间以 UTC 转为 `LocalDateTime` 写入 MySQL `DATETIME(6)`。

## 5. 有限重试与死信配置

```yaml
# notification-service：spring.rabbitmq 下
listener:
  simple:
    auto-startup: true
    acknowledge-mode: auto
    prefetch: 1
    default-requeue-rejected: false
    retry:
      enabled: true
      max-retries: 2
      initial-interval: 1s
      multiplier: 2
      max-interval: 5s
```

- `auto`：容器根据处理结果确认消息，不是 broker 一投递就确认。
- `prefetch: 1`：每个消费者最多持有一条未确认消息。
- 首次失败后最多再试两次，间隔约 1 秒、2 秒；每次数据库操作本身的等待时间另算。
- 这是消费者进程内的重试上限，不是跨崩溃、重启的全局次数上限。
- 最终失败：拒绝且不重新入队，由 RabbitMQ 死信策略转移。

**RabbitMQ 管理页面配置的策略：**

| 项目 | 值 |
|---|---|
| Vhost | `banking-lab` |
| Policy | `notification-dead-letter` |
| 匹配队列 | `^notification[.]transfer[.]completed[.]v1$` |
| `dead-letter-exchange` | `banking.events.dlx` |
| `dead-letter-routing-key` | `transfer.completed.v1.failed` |
| `dead-letter-strategy` | `at-least-once` |
| `overflow` | `reject-publish` |

死信交换机为 durable direct；死信队列为 durable Quorum。必须另建绑定：

```text
banking.events.dlx
  -- binding key: transfer.completed.v1.failed -->
notification.transfer.completed.v1.dlq
```

**死信 key 由 RabbitMQ 使用，Java 不需要再次发送。** 名称可以改，但策略中的 routing key 必须匹配交换机绑定。当前这部分由管理页面配置，Java 拓扑代码没有声明死信资源；重建环境时需要另行恢复配置。

## 6. 实际验证与排错记忆点

| 我们做的验证 | 用户报告结果 |
|---|---|
| 正常消费 | 事件消费并保存通知 |
| 停止通知服务后转账，再重启 | 转账成功，消息积压，重启后补入库 |
| 发布金额为 0 的事件 | 不入库，最终进入死信队列 |
| 停止 MySQL 后正常转账 | 正常事件处理失败，死信队列增加一条 |
| 恢复 MySQL，复制正常死信 JSON 重放 | 对应通知从 0 条变为 1 条 |
| 再次发布相同 JSON 和 eventId | 通知仍为 1 条 |

**我们遇到的现象：**源队列 `Ready=0、Unacked=0、Total=1`，死信队列没有增加。这个状态与 at-least-once 死信等待转移相符，需要检查策略、交换机、绑定和目标队列；不能只凭截图认定根因。用户已修复并验证通过，具体改动未记录。

| 复习问题 | 要记住的答案 |
|---|---|
| 启动后为什么可能不消费？ | 检查 `local` Profile、`auto-startup`、Vhost、队列名与 Consumers |
| Total 不为零就一定还在 Java 处理吗？ | 不一定，也可能是源 Quorum 队列保留着待转移死信 |
| `x-death.count` 是应用重试次数吗？ | 不是，它统计同一队列、同一原因的死信次数 |
| 数据库恢复会自动消费 DLQ 吗？ | 不会；当前采用手动复制原事件正文，发布回业务交换机 |
| 复制重放会删除原死信吗？ | 不会；本次练习保留原死信 |
| 重放能更换 eventId 吗？ | 不应更换；保持事件身份和内容不变，才能正确去重 |

精确重试次数没有通过独立计数验证；数据库故障期间重试耗尽与故障后人工重放已由用户确认，不能据此声称验证了“重试中途数据库恢复”。

## 7. 最后记住三点

1. **Outbox 保证转账和待发事件在同一数据库事务中提交。**
2. **发布成功、数据库标记失败时仍可能重发，所以采用至少一次投递 + 幂等消费，不是端到端恰好一次。**
3. **死信队列保存失败消息；修复原因后才重放。当前通知只是 MySQL 记录，没有真实短信或邮件发送。**

实现边界：当前发布器按单实例练习设计，未实现多实例抢占待发任务；失败时停止本批，前面的持续失败事件可能阻塞后续发布。单节点 Quorum 队列也不等于多节点高可用。
