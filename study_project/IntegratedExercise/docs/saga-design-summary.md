# 定期存款 Saga 设计总结

本项目用 Saga 完成一笔跨服务的定期存款。`deposit-service` 编排流程，管理 `deposit_saga` 和 `deposit_contract`。`transfer-service` 管理账户余额和 `funds_reservation`，负责预留、扣款和释放。两个服务各自提交本地数据库事务，通过 RabbitMQ 传递命令和业务回执。

## 1. 程序流程与状态变化

以一笔 **20 CNY 定期存款**为例。

| 步骤 | 执行的动作 | Saga 状态 | 资金预留状态 | 合同状态 |
| --- | --- | --- | --- | --- |
| 1. 提交 | `DepositSagaService.startDeposit()` 保存 Saga 和 `ReserveFunds` 命令 | `RESERVING_FUNDS` | — | — |
| 2. 预留 | `FundsReservationService.reserveFunds()` 预留 20 CNY。可用余额减少，账面余额保持原值 | `RESERVING_FUNDS` | `RESERVED` | — |
| 3. 确认预留 | `ReserveFundsResultListener.onMessage()` 收到预留成功回执，更新 Saga | `CREATING_DEPOSIT` | `RESERVED` | — |
| 4. 准备扣款 | `DepositSagaWorker.prepareCaptures()` 找到等待中的 Saga，调用 `DepositSagaService.prepareCapture()`。合同、Saga 状态和 `CaptureFunds` 命令一起提交 | `CAPTURING_FUNDS` | `RESERVED` | `PENDING` |
| 5. 扣款 | `FundsReservationService.captureFunds()` 按原预留金额扣减账面余额。扣款和结果一起提交 | `CAPTURING_FUNDS` | `CAPTURED` | `PENDING` |
| 6. 激活 | `DepositSagaService.completeAfterCapture()` 收到匹配的扣款回执后，激活合同、填写 `activated_at` 并完成 Saga | `COMPLETED` | `CAPTURED` | `ACTIVE` |

客户用 `POST /api/deposits` 发起申请，再用 `GET /api/deposits/{id}` 查询进度。扣款回执到达后，当前代码在同一事务中激活合同并完成 Saga，因此外部看到的状态直接从 `CAPTURING_FUNDS` 变为 `COMPLETED`。

## 2. 跨 Service 通信机制

| 机制 | 项目中的用途 |
| --- | --- |
| HTTP API | 客户提交存款和查询 Saga。相同用户用同一个 `Idempotency-Key` 重复提交相同请求，会拿到原 Saga |
| Transactional Outbox | deposit 把状态变更和待发命令一起提交，命令存在 `outbox_event`。transfer 把资金变更和业务结果一起提交，结果存在 `funds_command_result` |
| 定时发布与监听 | `OutboxPublisher` 读取待发记录。RabbitMQ 确认且消息未被退回后，发布器填写 `published_at`。各服务通过 `@RabbitListener` 消费自己的队列 |
| 标识与幂等 | `sagaId` 跟踪整笔存款，`commandId` 标识单条命令。transfer 遇到重复命令时重发已保存结果，deposit 根据 Saga ID、原命令 ID 和当前状态决定是否推进 |

`published_at` 记录消息发布。Saga 的业务状态等到匹配的业务回执才推进。

## 3. RabbitMQ 队列和数据流向

**命令**经 `banking.commands` 从 **deposit → transfer**。**回执**经 `banking.events` 从 **transfer → deposit**。两个 Direct Exchange 都用消息类型作为路由键。

| Queue | 消息类型 / 路由键 | 内容和用途 |
| --- | --- | --- |
| `transfer.funds.reserve.v1` | `funds.reserve.v1` | 预留命令，包含 `commandId`、`sagaId`、账户、发起人、金额和币种 |
| `deposit.funds.results` | `funds.reserved.v1` / `funds.reserve.rejected.v1` | 预留成功或拒绝回执，拒绝时附带失败原因 |
| `transfer.funds.capture.v1` | `funds.capture.v1` | 扣款命令。transfer 用 `sagaId` 找到原预留和金额 |
| `deposit.funds.capture.results` | `funds.captured.v1` | 扣款成功回执，触发合同激活和 Saga 完成 |
| `transfer.funds.release.v1` | `funds.release.v1` | 释放命令。transfer 用 `sagaId` 找到要解除的资金预留 |
| `deposit.funds.release.results` | `funds.released.v1` | 释放成功回执，触发补偿结束 |

回执沿用原命令的 `commandId` 和 `sagaId`，让 deposit 可以精确匹配是哪一步的结果。 [队列与绑定配置](../services/deposit-service/src/main/java/com/example/banking/deposit/messaging/SagaRabbitTopologyConfig.java)

## 4. 补偿（Compensation）

练习场景是**资金已预留，但存款创建在扣款命令入队前被明确拒绝**。本地演示用调试器调用 `prepareRelease()` 触发这条分支。

1. `DepositSagaService.prepareRelease()` 在同一事务中记录拒绝原因，把 Saga 从 `CREATING_DEPOSIT` 改为 `RELEASING_FUNDS`，取消已有的 `PENDING` 合同（如果有），并保存 `ReleaseFunds` 命令。
2. transfer 调用 `FundsReservationService.releaseFunds()`，将 `RESERVED` 改为 `RELEASED`。20 CNY 恢复可用，账面余额保持原值。释放结果随本地事务提交，再发出 `funds.released.v1`。
3. deposit 收到匹配的释放回执，用 `DepositSagaRepository.markFailedAfterRelease()` 检查合同已取消或不存在，再将 Saga 改为 `FAILED`，保留原始拒绝原因。

预留阶段因余额不足被拒绝时，没有产生资金预留，deposit 收到匹配的拒绝回执后可以直接进入 `FAILED`。已经确认扣款成功时，恢复工作继续推进合同激活。

## 5. Saga 设计序列图

下图包含成功、余额不足和释放补偿三个分支。图中的队列名和 `类名.方法名()` 可以直接在项目里定位。

```mermaid
sequenceDiagram
    autonumber
    actor U as 客户端
    participant D as deposit-service
    participant MQ as RabbitMQ
    participant T as transfer-service

    U->>D: POST /api/deposits
    D->>D: DepositController.startDeposit()<br/>→ DepositSagaService.startDeposit()
    Note over D: 同一事务保存 Saga 和 ReserveFunds 命令<br/>Saga = RESERVING_FUNDS
    D-->>U: 202 Accepted，返回 sagaId

    D->>MQ: OutboxPublisher.publishPending()<br/>发布 funds.reserve.v1
    MQ->>T: 队列 transfer.funds.reserve.v1<br/>ReserveFundsListener.onMessage()
    T->>T: ReserveFundsCommandService.handle()<br/>→ FundsReservationService.reserveFunds()

    alt 余额不足，预留被拒绝
        Note over T: 保存拒绝结果，无资金预留
        T->>MQ: OutboxPublisher.publishFundsResults()<br/>发布 funds.reserve.rejected.v1
        MQ->>D: 队列 deposit.funds.results<br/>ReserveFundsResultListener.onMessage()
        D->>D: DepositSagaRepository.applyReserveResult()
        Note over D: Saga 从 RESERVING_FUNDS → FAILED<br/>保存拒绝原因
    else 预留成功
        Note over T: 资金 = RESERVED，可用余额减少<br/>预留和成功结果一起提交
        T->>MQ: OutboxPublisher.publishFundsResults()<br/>发布 funds.reserved.v1
        MQ->>D: 队列 deposit.funds.results<br/>ReserveFundsResultListener.onMessage()
        D->>D: DepositSagaRepository.applyReserveResult()
        Note over D: Saga 从 RESERVING_FUNDS → CREATING_DEPOSIT

        alt 正常路径，创建合同并扣款
            D->>D: DepositSagaWorker.prepareCaptures()<br/>→ DepositSagaService.prepareCapture()
            Note over D: 同一事务创建 PENDING 合同并保存 CaptureFunds<br/>Saga 从 CREATING_DEPOSIT → CAPTURING_FUNDS
            D->>MQ: OutboxPublisher.publishPending()<br/>发布 funds.capture.v1
            MQ->>T: 队列 transfer.funds.capture.v1<br/>CaptureAndReleaseFundsListener.onMessage()
            T->>T: FundsReservationService.captureFunds()
            Note over T: 资金从 RESERVED → CAPTURED<br/>扣减账面余额并保存扣款结果
            T->>MQ: OutboxPublisher.publishFundsResults()<br/>发布 funds.captured.v1
            MQ->>D: 队列 deposit.funds.capture.results<br/>CaptureAndReleaseFundsResultListener.onMessage()
            D->>D: DepositSagaService.completeAfterCapture()
            Note over D: 合同从 PENDING → ACTIVE<br/>Saga 从 CAPTURING_FUNDS → COMPLETED<br/>两项一起提交
        else 补偿路径，扣款入队前明确拒绝
            D->>D: DepositSagaService.prepareRelease()<br/>本地演示由调试器触发
            Note over D: 同一事务记录原因、取消 PENDING 合同（如有）<br/>保存 ReleaseFunds，Saga → RELEASING_FUNDS
            D->>MQ: OutboxPublisher.publishPending()<br/>发布 funds.release.v1
            MQ->>T: 队列 transfer.funds.release.v1<br/>CaptureAndReleaseFundsListener.onMessage()
            T->>T: FundsReservationService.releaseFunds()
            Note over T: 资金从 RESERVED → RELEASED<br/>解除资金占用并保存释放结果
            T->>MQ: OutboxPublisher.publishFundsResults()<br/>发布 funds.released.v1
            MQ->>D: 队列 deposit.funds.release.results<br/>CaptureAndReleaseFundsResultListener.onReleaseMessage()
            D->>D: DepositSagaRepository.markFailedAfterRelease()
            Note over D: 收到匹配的释放回执后<br/>Saga 从 RELEASING_FUNDS → FAILED
        end
    end

    U->>D: GET /api/deposits/{id}<br/>DepositController.getDeposit()
    D-->>U: 返回 Saga 当前状态
```

[存款编排代码](../services/deposit-service/src/main/java/com/example/banking/deposit/saga/DepositSagaService.java) · [资金处理代码](../services/transfer-service/src/main/java/com/example/banking/transfer/reservation/FundsReservationService.java)

## 6. 基于 Saga 的分布式事务设计思路

1. **确定数据归属。** 由拥有数据的服务完成本地事务，由编排服务记录全局业务进度。
2. **按业务动作拆步骤。** 为每一步定义命令、成功回执、失败回执和允许的状态变化。先确认预留，再建合同，最后在确认扣款后激活。
3. **让每一步可恢复。** 业务状态与消息一起提交。Outbox 能在重启后找回待发消息，稳定的 `commandId` 能重放原始结果，状态条件能挡住迟到或重复的回执。
4. **在设计时确定补偿和终态。** 资金预留可以释放。已经确认扣款时，继续完成合同激活。回执超时表示结果未知，恢复时沿用原命令 ID。只有业务事实满足条件，Saga 才进入 `COMPLETED` 或 `FAILED`。

## 7. 已发布命令的超时扫描与重发

这段逻辑放在 **deposit-service**。它知道每笔 Saga 正在等哪个回执，因此只需要定期找出等太久的命令，把**原来的 Outbox 记录重新置为待发**，再交给现有 Publisher。

### 1. 怎么找出要重发的命令

定时任务按 `saga_id` 关联 `deposit_saga` 和 `outbox_event`。一条命令满足两个条件才会被选中。

- `published_at` 有值，而且距上次发布已超过等待阈值。练习中可以用 **30 秒**。
- Saga 仍处于这条命令对应的等待状态。**状态还没推进，表示业务回执还没被成功应用**，即使回执可能已经在 RabbitMQ 队列里。

|Saga 当前状态|等待的业务结果|超时后重发的原命令|
|---|---|---|
|`RESERVING_FUNDS`|预留结果|`funds.reserve.v1`|
|`CAPTURING_FUNDS`|扣款结果|`funds.capture.v1`|
|`RELEASING_FUNDS`|释放结果|`funds.release.v1`|

比如 Saga 已经是 `CAPTURING_FUNDS`，扫描只看这笔 Saga 的扣款命令。早先的预留命令即使发布很久，也不再符合条件。

### 2. 怎么重发

在现有 `DepositSagaWorker` 加一个定时任务，例如每 **10 秒**批量扫描一次。它只做一次带条件的数据库更新，把匹配记录的 `published_at` 清空。原记录的 `commandId`、`sagaId` 和消息内容都保留。

现有 `OutboxPublisher.publishPending()` 本来就会读取 `published_at IS NULL` 的记录，所以它会自动重发。RabbitMQ 再次确认后，Publisher 写入新的 `published_at`，下一轮等待从这个时间开始。 [DepositSagaWorker.java](C:/Workspace/渣打银行/study_project/IntegratedExercise/services/deposit-service/src/main/java/com/example/banking/deposit/saga/DepositSagaWorker.java) · [OutboxRepository.java (line 53)](C:/Workspace/渣打银行/study_project/IntegratedExercise/services/deposit-service/src/main/java/com/example/banking/deposit/outbox/OutboxRepository.java:53)

### 3. 为什么不会再扣一次钱

以 **扣款已成功，但 deposit 一直没收到回执** 为例。

```
deposit 仍是 CAPTURING_FUNDS，等待超时
        ↓
重发原 CaptureFunds，commandId 不变
        ↓
transfer 按 commandId 找到已保存的扣款成功结果
        ↓
重发 funds.captured.v1
        ↓
deposit 收到匹配回执，激活合同并完成 Saga
```

如果 transfer 查到原结果，就把**结果**重新置为待发，直接返回。如果原命令还没处理过，就按正常流程扣款并保存结果。原回执和重发回执都到达时，第一条推进 Saga，第二条因状态已变化而跳过。 [CaptureAndReleaseFundsListener.java (line 48)](C:/Workspace/渣打银行/study_project/IntegratedExercise/services/transfer-service/src/main/java/com/example/banking/transfer/messaging/CaptureAndReleaseFundsListener.java:48) · [DepositSagaRepository.java (line 146)](C:/Workspace/渣打银行/study_project/IntegratedExercise/services/deposit-service/src/main/java/com/example/banking/deposit/saga/DepositSagaRepository.java:146)

**超时只触发重发，业务回执才推进状态。** 因此，扣款超时的 Saga 继续保持 `CAPTURING_FUNDS`，既不会标成 `FAILED`，也不会转去释放资金。