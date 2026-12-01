# 方案二：Redis 业务 Offset 与回放

直接在 IDE 中运行 main，沿用 kafka 目录现有示例的写法；不需要启动 Spring Boot。

## 阅读顺序

1. `OrderProducerDemo`：发送订单的 CREATED、PAID、SHIPPED 状态。
2. `RedisOffsetConsumerDemo`：恢复位置、拉取消息、过滤重复、处理业务、提交进度。
3. `OrderService`：将订单状态写入 Redis，模拟业务落地。
4. `RedisBusinessOffsetStore`：按消费者组、Topic、Partition 保存业务进度。

主流程：

```text
比较 Kafka 位置与 Redis 业务进度
  → Kafka 超前：seek 回业务位置
  → poll 拉取消息
  → 过滤已经完成的消息
  → 写入订单状态
  → 保存 Redis 业务进度
  → 提交该分区的 Kafka Offset
```

Redis 中保存的是“下一条待处理 Offset”。例如 offset=10 的业务完成后保存 11，回放也 seek 到 11。
比较的是 poll 前的 Kafka position；不会把返回记录中合法的 Offset 空洞误判成漏消息。
首次没有业务进度时，从 Kafka 当前仍保留的最早位置开始。

## 运行

需要已经运行的 Kafka 和 Redis。默认连接：

- Kafka：`localhost:9092,localhost:9094,localhost:9096`
- Redis：`localhost:6379`，无密码，数据库 0
- Topic：`redis-offset-orders`
- 消费者组：`redis-business-offset-group`；可以通过 Consumer main 的第一个参数修改。

可以通过环境变量 `KAFKA_BOOTSTRAP_SERVERS`、`REDIS_HOST`、`REDIS_PORT` 覆盖地址。
项目已有 Kafka、Spring Data Redis 与 Lettuce 依赖，无需增加依赖。

如果 Broker 没开启自动建 Topic，先创建 Topic。例如使用 Kafka 自带命令：

```sh
kafka-topics.sh --bootstrap-server localhost:9092 --create --topic redis-offset-orders --partitions 3 --replication-factor 1
```

先运行 `OrderProducerDemo`，再运行 `RedisOffsetConsumerDemo`。
生产者的第一个参数可指定订单号。Redis 中可以看到：

```sh
HGETALL kafka:redis-offset-demo:orders
HGETALL kafka:business-offset:redis-business-offset-group
```

后一项的 field 为 `redis-offset-orders:分区号`，value 为下一条待处理 Offset。

## 观察回放和重复过滤

先消费一批订单并停止消费者，然后再运行生产者发送新订单。
消费者保持停止状态，用 Kafka 自带工具将这个示例组的 Offset 调到末尾：

```sh
kafka-consumer-groups.sh --bootstrap-server localhost:9092 --group redis-business-offset-group --topic redis-offset-orders --reset-offsets --to-latest --execute
```

重新运行消费者：Kafka 位置超前于 Redis 业务进度，日志会显示“回放”，新订单仍会被处理。
如改用 `--to-earliest`，重新运行时会显示“跳过重复”，已经完成的订单事件不会再次进入业务方法。
以上命令只用于这个学习示例组。

## 示例边界

每个分区同步处理，业务异常直接抛出并结束本次运行；修复业务后重新运行即可重试。
订单写入采用覆盖状态，便于说明重复写入同一事件的幂等效果。

业务写入与 Offset 保存是两次写操作，**不是原子事务，也不保证 Exactly-once**。
若业务成功而 Offset 未保存，重启会再次处理该事件，因此真实业务必须幂等。
如果业务写入 MySQL，可将业务数据与恢复 Offset 放在同一本地事务中，Redis 用于汇总进度。
已有业务进度所指向的历史消息必须仍在 Kafka 保留范围内；Redis 业务进度也需要可靠持久化。
