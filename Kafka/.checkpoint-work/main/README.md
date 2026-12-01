# 方案三：Checkpoint 挡板、水位线与 Pause/Resume

两个独立消费者组模拟交易系统 trade 和搜索系统 search。两份 Redis 订单 Hash 模拟各自数据库，无需安装 MySQL、Elasticsearch，也不需要启动 Spring Boot。

## 业务流程

```text
每个分区：PAID 订单 → CHECKPOINT → SHIPPED 订单
                       ↓
trade  到达挡板 → 暂停该分区 ─┐
search 到达挡板 → 暂停该分区 ─┤ 两个系统的全部 3 个分区到齐
                            ↓
                      生成两份 PAID 快照
                            ↓
                      比较订单 ID 与状态
                            ↓ 一致
                       发布 RELEASED
                            ↓
                    两个系统 resume，处理 SHIPPED
```

- 同一个 Checkpoint ID 会被明确发送到全部 3 个分区，Headers 中用 `checkpoint` 标记。
- 每个系统独立保存业务 nextOffset，只有业务成功才推进，并按分区提交 Kafka Offset。
- `pause()` 只暂停分区拉取；已在本批返回的后续消息通过 `seek(checkpointOffset + 1)` 和 `break` 留待恢复后处理。
- 暂停期间仍持续 `poll()`；Redis 发布 RELEASED 后，由各消费者自己的线程执行 `resume()`。
- 上水位线是同一分区内两个系统进度的最大值，下水位线是最小值，单位均为下一条待处理 Offset。水位用于观察追赶；是否完成对齐以每个系统、每个分区到达同一 Checkpoint 为准。
- 重启或 Rebalance 后，从 Redis 恢复业务位置，并恢复已经持久化且尚未释放的挡板。

## 文件

| 文件 | 职责 |
|---|---|
| CheckpointProducerDemo | 每个分区发送订单、Checkpoint、挡板后订单 |
| CheckpointConsumerDemo | 处理业务、到达挡板后暂停、释放后恢复 |
| CheckpointCoordinatorDemo | 查看水位线、等待全部到齐、快照对账、释放挡板 |
| CheckpointStore | Redis 中的订单、业务进度、挡板状态与快照 |
| CheckpointConfig | Kafka/Redis 连接及固定的分区、系统配置 |

## 跑起来

### 1. 启动 Kafka 与 Redis

默认 Kafka：`localhost:9092,localhost:9094,localhost:9096`。
默认 Redis：`localhost:6379`，无密码，数据库 0。
项目已有 Kafka、Spring Data Redis 与 Lettuce 依赖，无需修改 pom。

如连接不同，在 IDEA 各个运行配置的 Environment variables 中设置：

```text
KAFKA_BOOTSTRAP_SERVERS=localhost:9092,localhost:9094,localhost:9096
REDIS_HOST=localhost
REDIS_PORT=6379
```

这些 main 直接读取环境变量，不读取 application.yml。

### 2. 创建固定 3 个分区的 Topic

在你原来的 WSL Kafka 安装目录执行：

```bash
cd ~/apps/kafka_2.13-4.4.0
bin/kafka-topics.sh --bootstrap-server localhost:9092 \
  --create --if-not-exists --topic checkpoint-orders \
  --partitions 3 --replication-factor 1
```

这个示例的分区数固定为 3，消费者组固定为 trade、search。使用独立 Topic 和 Redis 前缀，不影响方案二。

### 3. 在 IDEA 中创建并启动四个 Application 运行配置

使用 JDK 17，classpath/module 选择 SpringDemo：

| 配置名 | Main class（包名均为 com.kuiliu.kafka.checkpoint） | Program arguments |
|---|---|---|
| 对账协调器 | CheckpointCoordinatorDemo | 留空 |
| 交易消费者 | CheckpointConsumerDemo | `trade 0` |
| 搜索消费者 | CheckpointConsumerDemo | `search 1000` |
| 订单与挡板生产者 | CheckpointProducerDemo | 留空 |

消费者参数依次为系统名、每条业务消息的处理延迟毫秒数。search 故意慢 1 秒，便于看到追赶过程。
两个消费者配置同时运行；如果 IDEA 提示替换当前实例，允许多个实例，或分别创建两个配置。
先启动协调器、两个消费者，最后运行生产者。每个系统在本示例中只启动一个实例；协调器也只启动一个实例。

生产者默认生成唯一 Checkpoint ID，并打印在控制台。再次演示直接重新运行生产者即可，若手动传入 ID 则每次必须换一个新 ID。

### 4. 看日志与结果

```text
[trade] 到达 CP-...，暂停分区 0，nextOffset=2
[search] 到达 CP-...，暂停分区 0，nextOffset=2
...
[CP-...] 对账：交易订单数=3，搜索订单数=3，结果=一致
[trade] CP-... 对账完成，恢复分区 0
[trade] 处理订单：CP-...-ORDER-0 -> SHIPPED
```

分区处理顺序和日志顺序可能不同。协调器每秒输出各分区的 lower/upper 水位线。
首次运行，PAID、Checkpoint、SHIPPED 分别占用各分区的 0、1、2 号 Offset。
因此挡板处 nextOffset 为 2；SHIPPED 完成后为 3。重复运行时 Offset 会继续递增。

在 WSL 查看 Redis：

```bash
redis-cli HGETALL kafka:checkpoint-demo:orders:trade
redis-cli HGETALL kafka:checkpoint-demo:orders:search
redis-cli HGETALL kafka:checkpoint-demo:offsets:trade
redis-cli HGETALL kafka:checkpoint-demo:offsets:search
redis-cli HGETALL kafka:checkpoint-demo:checkpoints
```

把下面的 CP-ID 替换为生产者打印的实际 ID：

```bash
redis-cli HGETALL kafka:checkpoint-demo:arrivals:CP-ID
redis-cli HGETALL kafka:checkpoint-demo:snapshot:CP-ID:trade
redis-cli HGETALL kafka:checkpoint-demo:snapshot:CP-ID:search
```

快照保留的是挡板前 PAID 状态，实时订单最后变为 SHIPPED。后续账期的快照也会包含更早的历史订单，本示例对账的是“截至挡板的订单状态”，并非账期内增量金额。

如果想仔细观察暂停效果，可以先只启动两个消费者与生产者：它们会停在挡板，实时订单仍为 PAID。再启动协调器，对账后才会变为 SHIPPED。

## 示例边界

本例只保留业务流程。对账比较两份订单状态 Map；不一致就保持暂停，修复对应数据后协调器下一轮重试。
没有增加超时、告警、生产级分布式锁、多协调器选主、Redis 原子写入或跨库事务。
业务状态、业务 Offset 和到达状态是多次 Redis 写入，写入中断可能需要人工恢复，不保证 Exactly-once。
业务处理异常直接结束该消费者，修复后重新运行。
不要在演示过程中重置 Topic、清空 Redis、改变分区数或复用 Checkpoint ID。

生产环境将两份订单 Hash 换成各自数据库/索引，并保证业务落地和恢复进度的一致性。
所有生产者需要共同遵守每分区的挡板顺序；本例由一个生产者演示顺序，未处理多生产者并发切账和迟到事件。
已有 Offset 对应的历史消息应仍在 Kafka 保留范围内。
