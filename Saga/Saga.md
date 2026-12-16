# Saga 模式与分布式事务学习笔记

> 面向银行 Senior Technical Lead 面试：原理、架构选型、可靠性、故障恢复与实践。

**视频来源：** [Hello Interview — Distributed Transactions Explained: 2 Phase Commit vs Saga Pattern](https://www.bilibili.com/video/BV1fYGR6HECR/)，时长 14:46。[YouTube 原版](https://www.youtube.com/watch?v=DOFflggE_0Q)。

**说明：** 本笔记根据视频页面的详细简介及此前总结整理，并补充银行业务案例、示意图及 Java 实现。未能直接读取视频音轨或字幕，因此不是逐字稿，也不保证每个补充知识点均在视频中出现。图表为重新绘制的学习示意图，使用 Mermaid 语法；代码为教学示例，未执行集成测试。

## 1. 核心学习重点

- 本地事务与分布式事务的区别。
- 两阶段提交（2PC）的工作原理及阻塞、锁和协调者故障问题。
- Saga：将业务事务拆分为多个本地事务，通过重试和补偿处理失败。
- Choreography（事件协同）与 Orchestration（集中编排）。
- 最终一致性、事务发件箱（Transactional Outbox）、幂等性。
- 持久化工作流状态、故障恢复、对账与人工干预。
- Temporal、AWS Step Functions 等工作流编排工具。

## 2. 为什么需要分布式事务？

单体应用使用同一数据库时，可以通过一个 ACID 事务完成多个数据库操作。微服务拥有独立数据库时，一个业务流程可能跨越多个事务边界。

```mermaid
flowchart TD
    subgraph Monolith[单体应用]
        A[应用 @Transactional] --> D[(同一数据库：订单、库存、支付)]
    end
    subgraph Microservices[微服务架构]
        O[订单服务] --> OD[(订单库)]
        I[库存服务] --> ID[(库存库)]
        P[支付服务] --> PD[(支付库)]
        O --> I --> P
    end
```

Spring `@Transactional` 通常只管理当前事务管理器所控制的资源，不能自动回滚其他微服务已经提交的事务。

ACID：Atomicity（原子性）、Consistency（一致性）、Isolation（隔离性）、Durability（持久性）。

## 3. 两阶段提交（2PC）

2PC 通过事务协调者协调各参与者的提交决定。

```mermaid
sequenceDiagram
    participant C as 协调者
    participant A as 服务 A
    participant B as 服务 B
    Note over C,B: 第一阶段：Prepare
    C->>A: Prepare
    C->>B: Prepare
    A-->>C: YES（已准备）
    B-->>C: YES（已准备）
    Note over C,B: 第二阶段：Commit
    C->>A: Commit
    C->>B: Commit
    A-->>C: ACK
    B-->>C: ACK
```

- **Prepare：** 参与者准备提交，持久化必要信息并可能持有数据库锁，然后投票。
- **Commit/Abort：** 全部同意时，协调者持久化提交决定并通知参与者；有参与者拒绝时，协调者决定中止。

| 问题 | 影响 |
|---|---|
| 阻塞 | 已准备的参与者可能等待协调者恢复 |
| 长时间持锁 | 影响并发操作 |
| 协调者故障 | 事务可能处于不确定状态 |
| 慢参与者 | 整个事务被拖慢 |
| 耦合 | 参与者必须支持共同的事务协议 |
| 扩展性 | 跨节点协调带来额外开销 |

不建议自行实现跨独立微服务的 2PC，但 2PC 在分布式数据库和受管理的事务系统中仍有合理用途。2PC 本身保证原子提交，不单独保证全局隔离性。

## 4. Saga 模式与补偿事务

Saga 将一个长业务事务拆成多个独立提交的本地事务。需要撤销的已完成步骤应设计对应的补偿操作。

### 4.1 正常流程

```mermaid
flowchart LR
    T1[创建订单 T1] --> T2[预留库存 T2] --> T3[支付 T3] --> T4[确认订单 T4]
    T4 --> S[成功]
    classDef ok fill:#dcfce7,stroke:#16a34a,color:#14532d
    class T1,T2,T3,T4,S ok
```

### 4.2 失败与补偿

假设支付已明确失败且未扣款：

```mermaid
flowchart TD
    T1[创建订单：已提交] --> T2[预留库存：已提交] --> T3[支付：明确失败]
    T3 --> C2[释放库存 C2] --> C1[取消订单 C1] --> E[恢复业务一致性]
    classDef ok fill:#dcfce7,stroke:#16a34a,color:#14532d
    classDef fail fill:#fee2e2,stroke:#dc2626,color:#7f1d1d
    classDef comp fill:#fef3c7,stroke:#d97706,color:#78350f
    class T1,T2,E ok
    class T3 fail
    class C1,C2 comp
```

通常按依赖关系的逆序执行补偿，但也可以根据业务规则并行或使用其他顺序。

| 正向事务 | 补偿事务 |
|---|---|
| 创建订单 | 取消订单 |
| 预留库存 | 释放库存 |
| 账户扣款 | 按会计规则生成冲正分录 |
| 占用授信额度 | 释放额度 |
| 创建预约 | 取消预约 |

**补偿不是数据库回滚。** 回滚撤销未提交的数据修改；补偿是新的业务事务，用于抵消已提交操作的业务影响。补偿不一定能恢复所有外部副作用，也不能保证中间状态不可见。

## 5. 两种 Saga 实现方式

### 5.1 Choreography（事件协同）

没有中央编排者，各服务通过事件驱动下一步。

```mermaid
sequenceDiagram
    participant O as 订单服务
    participant K as Kafka
    participant I as 库存服务
    participant P as 支付服务
    O->>K: OrderCreated
    K->>I: OrderCreated
    I->>I: 预留库存并提交
    I->>K: InventoryReserved
    K->>P: InventoryReserved
    P->>P: 支付并提交
    P->>K: PaymentCompleted
    K->>O: PaymentCompleted
    O->>O: 确认订单
```

优点：服务间直接依赖较少，天然适合 Kafka、RabbitMQ 等事件驱动架构。缺点：流程分散，复杂业务的依赖关系、补偿、超时及排障难以统一管理。

### 5.2 Orchestration（集中编排）

中央 Saga Orchestrator 根据持久化状态决定下一步，发送命令、接收结果、处理重试与补偿。

```mermaid
flowchart TD
    S[Saga Orchestrator] <--> W[(持久化工作流状态)]
    S <-->|命令与结果| O[订单服务]
    S <-->|命令与结果| I[库存服务]
    S <-->|命令与结果| P[支付服务]
    O --> OD[(订单库)]
    I --> ID[(库存库)]
    P --> PD[(支付库)]
```

| 维度 | Choreography | Orchestration |
|---|---|---|
| 中央控制者 | 无 | 有 |
| 通信方式 | 事件 | 命令与结果，可使用消息或 RPC |
| 业务流程 | 分散在各服务 | 集中定义 |
| 排障 | 相对困难 | 流程可视性更好 |
| 复杂流程 | 管理难度较高 | 更适合 |
| 补偿控制 | 分布式 | 集中协调 |
| 示例技术 | Kafka、RabbitMQ | Temporal、Step Functions，也可结合 Kafka |

银行复杂业务通常更适合集中编排，以支持可观察性、审计、恢复和运营控制。编排者需具备高可用性和持久化执行能力。

## 6. Transactional Outbox（事务发件箱）

### 6.1 双写问题

```java
@Transactional
public void createOrder(Order order) {
    orderMapper.insert(order);
    // 错误示范：普通数据库事务不会自动保证 Kafka 与数据库原子提交。
    kafkaTemplate.send("order-created", order);
}
```

| 故障 | 后果 |
|---|---|
| 数据库提交，Kafka 发送失败 | 订单存在，下游却未收到通知 |
| Kafka 已接收事件，数据库回滚 | 下游收到无效业务事件 |
| 发送时应用崩溃 | 发送结果可能未知 |

### 6.2 解决方案

在同一个本地数据库事务中同时写入业务表和 Outbox 表；提交后，由独立的 Relay 发布消息。

```mermaid
flowchart TD
    S[订单服务] --> TX
    subgraph TX[同一个数据库事务]
        O[(orders 业务表)]
        B[(outbox_events 事件表)]
    end
    B -->|提交后轮询或 CDC| R[Outbox Relay / Debezium]
    R --> K[Kafka]
    K --> C[下游微服务]
```

### 6.3 Spring Boot + MyBatis 示例

```java
@Transactional
public void createOrder(Order order) {
    // 1. 保存业务数据
    orderMapper.insert(order);

    // 2. 构建领域事件
    OutboxEvent event = new OutboxEvent();
    event.setEventId(UUID.randomUUID().toString());
    event.setAggregateId(order.getId().toString());
    event.setEventType("OrderCreated");
    event.setPayload(toJson(order));
    event.setStatus("PENDING");
    event.setCreatedAt(LocalDateTime.now());

    // 3. 同一事务保存事件：两个 Mapper 必须使用同一事务资源
    outboxMapper.insert(event);
    // 两条记录同时提交或同时回滚
}
```

### 6.4 Outbox 表设计

| 字段 | 作用 |
|---|---|
| event_id | 唯一事件 ID（主键） |
| aggregate_id | 业务实体 ID |
| event_type | 事件类型 |
| payload | 事件内容 |
| status | 发布状态 |
| retry_count | 重试次数 |
| next_retry_at | 下次重试时间 |
| created_at | 创建时间 |
| published_at | 发布时间 |

轮询方案可增加 `(status, next_retry_at, event_id)` 复合索引，使用租约或适当的并发领取策略防止多个 worker 无控制地抢占。收到 Kafka 成功确认后再更新发布状态；崩溃仍可能造成重复发送。

发布方式：Polling Publisher（定期扫描）或 CDC（Change Data Capture，例如 Debezium 监听已提交的数据库变更）。CDC 方案不一定需要轮询相关的状态字段。

Outbox 保证业务数据与事件记录原子保存，不保证端到端恰好一次交付。发布和消费需要可靠重试及幂等设计。

## 7. Idempotency（幂等性）

例如 Relay 已将消息发给 Kafka，却在更新 Outbox 状态前崩溃。重启后重复发送消息是正常情况。银行系统必须防止重复扣款。

```mermaid
flowchart TD
    E[收到 Event ID 1001] --> D{Inbox 中是否已有该 ID?}
    D -->|否| T[同一事务：插入 Inbox 并执行业务]
    D -->|是| S[跳过重复消息]
    T --> A[提交后确认 Kafka 消息]
    S --> A
```

```java
@Transactional
public void consumePaymentEvent(PaymentEvent event) {
    // event_id 上有唯一约束，原子插入；已存在时返回 0
    int inserted = inboxMapper.insertIfAbsent(event.getEventId());
    if (inserted == 0) {
        return; // 重复事件，不再执行业务
    }
    // 业务更新和 Inbox 必须使用同一本地事务
    paymentService.process(event);
}
```

注意：这里假设 `process` 仅进行同一数据库事务内的业务操作。若调用外部支付 API，应使用外部系统支持的稳定幂等键、状态查询及对账机制。Kafka offset 应在本地业务提交后确认；业务级重复请求也应使用稳定业务键去重，而非仅依赖消息 ID。

## 8. 故障恢复策略

| 故障场景 | 应对策略 |
|---|---|
| 临时网络错误 | 指数退避重试，可加入抖动 |
| 服务不可用 | 有上限的重试与告警 |
| 明确业务失败 | 按业务规则补偿或终止 |
| 重复消息 | 幂等消费者 |
| Kafka 发布失败 | Transactional Outbox |
| 编排者崩溃 | 恢复持久化工作流 |
| 补偿失败 | 安全重试、告警和人工处理 |
| 请求超时 | 判断真实执行结果 |
| 消息乱序 | 状态机校验及事件版本 |
| 无法自动恢复 | 人工干预、对账、审计 |

**超时不等于失败。** 外部系统可能已完成扣款，只是响应丢失。此时不能直接认为未扣款；应查询交易状态、使用同一幂等键安全重试，或进入对账及人工处理流程。

## 9. Saga 持久化状态机

```mermaid
stateDiagram-v2
    [*] --> STARTED
    STARTED --> IN_PROGRESS
    IN_PROGRESS --> COMPLETED: 全部成功
    IN_PROGRESS --> COMPENSATING: 明确业务失败
    IN_PROGRESS --> RECONCILING: 执行结果未知
    RECONCILING --> IN_PROGRESS: 确认状态后继续
    RECONCILING --> MANUAL_REVIEW: 无法确认
    COMPENSATING --> COMPENSATED: 补偿成功
    COMPENSATING --> RETRYING: 补偿暂时失败
    RETRYING --> COMPENSATING: 重试
    RETRYING --> MANUAL_REVIEW: 重试耗尽
    COMPLETED --> [*]
    COMPENSATED --> [*]
```

推荐持久化字段：`saga_id`、`business_id`、`current_step`、`status`、`retry_count`、`last_error`、`updated_at`、`version`。还应保存各步骤执行记录及幂等键。

状态转换与下一步待发送命令可通过同一事务写入 Outbox。重启后根据已保存状态恢复，而非重新执行整个流程。并发恢复需通过版本控制、租约或工作流引擎的任务调度能力避免竞争。

## 10. Saga 与 2PC 对比

| 维度 | 2PC | Saga |
|---|---|---|
| 一致性 | 分布式原子提交 | 最终业务一致性 |
| 事务 | 全局协调事务 | 多个本地事务 |
| 锁 | 可能跨阶段持有 | 通常仅本地事务期间持有数据库锁 |
| 恢复 | 提交或中止协议 | 重试、补偿及对账 |
| 全局隔离 | 取决于事务系统 | 不自动提供 |
| 长流程 | 通常不适合 | 适合 |
| 补偿 | 通常不需要业务补偿 | 需要业务特定的补偿设计 |
| 独立微服务 | 限制较多 | 相对灵活 |
| 实现难点 | 分布式提交协调 | 业务故障处理 |

若多个数据分区间确实需要严格原子事务，可以考虑 Spanner 或 CockroachDB 等具备分布式事务能力的数据库，而非自行开发 2PC。Saga 不等于无锁：业务预留、语义锁、乐观锁和数据库约束仍可能必要。

## 11. 银行业务案例：Customer Onboarding（客户开户）

以下为面试练习设计，并非对 Standard Bank 实际内部架构的描述。

```mermaid
flowchart TD
    A[创建开户申请] --> K[身份验证 KYC]
    K --> R[风险与 AML 检查]
    R --> Q{审批通过?}
    Q -->|否| X[拒绝申请并保留审计记录]
    Q -->|是| C[创建账户]
    C --> V[激活账户]
    V --> N[发送确认通知]
    N --> E[完成]
    V -->|暂时失败| RET[重试激活]
    RET --> V
```

- 风险检查拒绝：停止后续开户并更新申请状态。
- 创建账户成功但激活失败：优先根据业务规则重试；必要时执行冻结或关闭流程。
- 通知失败：通常重试通知，而非取消已成功开立的账户。
- KYC、AML 与审计记录：按监管和留存规则保存，不能随意删除。
- 核心账务：仍需账本层面的原子记账、余额约束、复式记账和对账机制，不能用 Saga 替代这些保证。

复杂流程还应明确不可逆的关键步骤（pivot transaction），在它之前允许补偿，在它之后尽量通过可靠重试完成必要步骤。

## 12. 推荐实践架构（不依赖 Spring Cloud）

```mermaid
flowchart TD
    U[客户端] --> G[Kong API Gateway]
    subgraph K8s[Kubernetes]
        G --> API[Onboarding API]
        API --> S[Saga Orchestrator]
        S --> W[(工作流状态库)]
        S <--> K[Kafka 命令与事件]
        K <--> C[Customer Service]
        K <--> R[Risk Service]
        K <--> A[Account Service]
        C --> CD[(MySQL: Data + Outbox + Inbox)]
        R --> RD[(MySQL: Data + Outbox + Inbox)]
        A --> AD[(MySQL: Data + Outbox + Inbox)]
    end
```

| 组件 | 职责 |
|---|---|
| Kong | 外部 API、认证与限流 |
| Spring Boot | 业务微服务 |
| MyBatis | 数据库访问 |
| MySQL | 本地事务和持久化状态 |
| Kafka | 异步命令和事件 |
| Outbox / Inbox | 可靠发布与消费幂等 |
| Saga Orchestrator | 工作流协调、重试与补偿 |
| Kubernetes | 部署、扩缩容与可用性 |
| OpenTelemetry | 分布式追踪 |

实践验证建议：先实现三个服务的正常流程，再依次模拟业务失败、Kafka 不可用、重复消息、超时、编排者重启和补偿失败。验证最终业务状态、数据库记录及审计日志。

## 13. 高频面试问题及参考答案

1. **什么是 Saga？** 将跨服务业务事务拆分为多个本地事务，借助重试和补偿完成业务一致性控制。
2. **Saga 与 2PC 的区别？** 2PC 协调原子提交，Saga 独立提交各本地事务，并通过完成流程或补偿恢复一致性。
3. **回滚与补偿的区别？** 回滚撤销未提交修改，补偿是抵消已提交操作的新业务事务。
4. **Choreography 与 Orchestration 的区别？** 前者通过事件分散协调，后者通过中央工作流管理步骤和状态。
5. **如何保证可靠事件发布？** 同一数据库事务写入业务表和 Outbox，通过轮询或 CDC 发布已提交的事件。
6. **如何处理 Kafka 重复消息？** 唯一事件或业务 ID、数据库唯一约束、同一事务内的 Inbox 与业务更新。
7. **补偿失败怎么办？** 保存故障状态、安全重试、告警、人工恢复及对账。
8. **编排者崩溃怎么办？** 从持久化工作流状态恢复，使用幂等操作避免重复业务副作用。
9. **Saga 是否保证 ACID？** 本地事务可以具备 ACID，但 Saga 不自动提供全局原子性和隔离性。
10. **如何处理并发 Saga？** 业务预留、语义锁、乐观锁、版本检查和本地数据库约束。

## 14. 面试英文参考答案（附中文）

> The Saga pattern breaks a distributed business transaction into a sequence of local transactions. Each microservice commits its own transaction independently. If a step fails, the system can execute compensating transactions to counteract previously completed operations.
>
> There are two major approaches: choreography and orchestration. For complex banking workflows, I would prefer orchestration because it provides better visibility, centralized workflow management and failure recovery.
>
> To make Saga reliable in production, I would introduce the Transactional Outbox Pattern, idempotent consumers, persistent workflow states, retry mechanisms and reconciliation processes. Saga provides eventual business consistency rather than global ACID guarantees, so we must evaluate the consistency requirements of each business operation.

中文：Saga 将分布式业务事务拆分为一系列本地事务，每个微服务独立提交。如果某一步失败，可以通过补偿事务抵消此前已完成操作的影响。复杂银行流程通常更适合集中编排，因为它提供更好的可见性、流程管理和故障恢复能力。在生产环境中，应结合事务发件箱、幂等消费者、持久化状态、重试及对账机制。Saga 提供最终业务一致性而不是全局 ACID 保证，因此必须评估每项业务的一致性要求。

## 15. 学习与面试检查清单

- [ ] 掌握 Saga 和 2PC 的基本机制。
- [ ] 解释本地事务与分布式事务的区别。
- [ ] 理解补偿事务及其局限性。
- [ ] 对比事件协同与集中编排。
- [ ] 使用 Spring Boot + MyBatis 实现 Outbox。
- [ ] 实现 Kafka 幂等消费者。
- [ ] 掌握持久化 Saga 状态和故障恢复。
- [ ] 设计客户开户 Saga 及其异常处理方案。
- [ ] 用英文解释整个架构及关键设计决策。

**最终重点：** 对 Senior Technical Lead 而言，最重要的不是记忆框架 API，而是能够解释 Saga、本地事务、Kafka、Outbox、幂等和补偿如何组合成可靠的分布式系统，并说明各组件故障时如何恢复。

### 延伸阅读

- [AWS Prescriptive Guidance — Saga Patterns](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/saga.html)
- [AWS — Saga Orchestration](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/saga-orchestration.html)
- [AWS — Saga Choreography](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/saga-choreography.html)
- [AWS — Transactional Outbox](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html)
