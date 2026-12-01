**Outbox（本地消息表）**用来解决一个常见问题：服务既要更新数据库，又要发送消息，但数据库提交和消息发送不是同一个原子操作。Outbox 把`“业务数据变更`”和`“待发送消息`”写进**同一个数据库事务**，再由后台程序异步发送消息。

### 基本流程

以创建订单并通知库存服务为例：

1. 开启数据库事务。
2. 保存订单。
3. 在 `outbox` 表插入一条待发送消息。
4. 提交事务。
5. 后台任务读取待发送消息并发送到 Kafka、RabbitMQ 等消息系统。
6. 发送成功后，将这条消息标记为已发送。
7. 消费者按消息 ID 去重，再执行业务。

```
一个数据库事务
  ├─ 保存订单
  └─ 写入 Outbox 消息
         ↓ 提交
后台任务 → 消息队列 → 消费者去重并处理
```

这样，订单和待发送消息要么一起提交，要么一起回滚，不会出现“订单保存成功，但应用崩溃导致消息没发出去”的情况。

### 简化的表结构

```
CREATE TABLE outbox (
    id           BIGINT PRIMARY KEY AUTO_INCREMENT,
    message_id   VARCHAR(100) NOT NULL UNIQUE,
    aggregate_id VARCHAR(100) NOT NULL,
    event_type   VARCHAR(100) NOT NULL,
    payload      JSON NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'NEW',
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at      TIMESTAMP NULL
);
```

- `message_id`：消息唯一 ID，用于发送、重试和消费端去重。
- `aggregate_id`：关联的业务对象 ID，例如订单号。
- `payload`：消息内容。
- `status`：例如 `NEW`、`SENT`；也可以增加发送次数和下次重试时间。

### Java 中写入业务数据和 Outbox

两者必须使用**同一个数据库事务、同一个数据源**：

```
@Transactional
public void createOrder(CreateOrderCommand command) {
    Order order = orderRepository.save(
        new Order(command.orderNo(), command.amount())
    );

    OutboxMessage message = new OutboxMessage(
        UUID.randomUUID().toString(),
        order.getOrderNo(),
        "OrderCreated",
        toJson(order),
        "NEW"
    );

    outboxRepository.save(message);
}
```

提交后，订单和 Outbox 消息同时存在；事务失败时两者一起回滚。

### 后台发送与重试

后台任务定期读取 `NEW` 消息，发送成功后标记为 `SENT`：

```
@Scheduled(fixedDelay = 1000)
public void publishPendingMessages() {
    List<OutboxMessage> messages = outboxRepository.findTop100ByStatusOrderById("NEW");

    for (OutboxMessage message : messages) {
        try {
            messageBroker.send(
                message.getEventType(),
                message.getMessageId(),
                message.getPayload()
            );

            message.markSent();
            outboxRepository.save(message);
        } catch (Exception e) {
            // 保持待发送状态，稍后重试；实际项目应记录错误并设置退避时间
        }
    }
}
```

有个重要情况：消息可能已经成功发到队列，但服务在标记 `SENT` 前崩溃。重启后它会再次发送。所以 Outbox 通常保证的是**消息至少发送一次**，而不是绝不重复。消费者需要用 `message_id` 去重；如果队列支持，也可以结合它的幂等或事务能力。

### 实际使用时注意

- 业务表和 Outbox 表必须在同一个本地事务中提交。
- 消息发送失败要可重试，并设置退避、错误日志和告警，避免无限快速重试。
- 多个后台实例并行发送时，要用行锁、状态抢占等方式避免重复抢同一批任务；消费者仍要做去重。
- 处理成功的 Outbox 记录需要按保留策略归档或清理。
- 消费者应把“检查消息是否处理过、执行业务、记录已处理”放在合适的事务中，避免去重记录与业务操作不一致。

一句话概括：**先在同一个事务里保存业务数据和待发送消息，再可靠地异步发送；允许消息重发，由消费者幂等处理。**