# 银行微服务综合练习：任务计划与进度

最后更新：2026-12-18。

## 执行方式

- 2026-12-11 用户要求：后续对话使用英语；继续由用户手动执行练习。
- 本文作为后续每次任务的阶段与进度依据；每次继续前先阅读。
- 用户手动操作，助手分步指导、解释和审查。默认不替用户编写业务代码、运行测试或启动服务；明确授权的操作除外。
- 每次推进一个可验证的小步骤，根据用户反馈继续；不能将代码已写完或编译通过等同于阶段完成。
- 按以下顺序推进。如确需调整阶段顺序，先说明原因并与用户确认。
- 完成结果和下一步持续更新到本文。不将尚未执行的建议记录为已完成。

## 八阶段计划

| 阶段 | 创建内容 | 完成标志 |
| --- | --- | --- |
| ① 环境与基础设施 | Docker Desktop、Compose、PostgreSQL、MySQL、Redis、RabbitMQ | 容器健康，能连接数据库和 MQ |
| ② 转账功能 | 转账服务、数据库迁移、两个预置账户 | 能转账；余额不足和重复请求不会错误扣款 |
| ③ 同步服务调用 | 风控服务、RestClient、调用超时 | 超限被拒绝；风控不可用时不扣款 |
| ④ 异步通知 | Outbox 发布、RabbitMQ 消费、通知入库 | 通知服务停止后重启，能补消费且不重复通知 |
| ⑤ 身份认证 | Keycloak、用户身份、服务身份 | 用户不能操作他人账户；无服务令牌不能调用风控 |
| ⑥ 网关入口 | Kong 路由、JWT 插件、限流 | 用户统一通过 Kong 访问，内部风控调用不经过 Kong |
| ⑦ 容器化联调 | 三个应用镜像、完整 Compose | 整套系统可通过 Compose 启动和验证 |
| ⑧ Kubernetes | Deployment、Service、配置、Secret、存储、KIC、Helm | 同一套功能在本地 Kubernetes 中通过验证；完成 KIC Chart 使用及风控最小 Chart 实验 |

## 后续专题 To-Do（2026-12-10 用户要求）

提醒检查点：阶段⑧总结前，或用户提前开始生产部署专题时，助手须主动提醒并重新核对此清单。暂不改变当前迁移/Kong/Helm顺序，不自动实施生产改造。此为随项目推进触发的提醒，不是定时通知；讨论完成与实际改造完成分开记录。

- [ ] 专题一：replicas > 1 时各组件的前提与改造。逐项讨论 risk-service、transfer-service、notification-service、Kong、Keycloak、PostgreSQL、MySQL、RabbitMQ；明确哪些只需调整部署，哪些需要应用或集群协议改造。
- [ ] 业务多副本：Service分流、跨实例状态与令牌缓存、数据库连接预算、转账并发/幂等、Outbox任务领取与重复发布、通知竞争消费/去重/顺序。
- [ ] 运行保障：多节点镜像交付、资源预算、拓扑分布、探针、优雅停机、滚动更新、PDB及故障验证；区分扩容和高可用，单节点多副本不能抵御节点故障。
- [ ] 有状态多副本：独立PVC与volumeClaimTemplates、数据库复制/主从入口/切换、RabbitMQ节点身份/Cookie/发现与quorum成员、Keycloak生产数据库及集群配置；不直接扩当前固定PVC的StatefulSet。
- [ ] 专题二：生产数据库部署方式选择。比较Kubernetes内（成熟Operator）、集群外虚拟机/物理机/企业数据库平台、托管数据库，结合团队能力及恢复目标选择。
- [ ] 数据库与微服务协作：内外部DNS/连接地址、是否需要Kubernetes Service抽象及其边界、网络/TLS/Secret/连接池、写入口与只读入口、复制延迟及转账一致性；PVC/PV与实际存储、复制高可用、备份/PITR分别解决什么问题。
- [ ] 输出适合本练习的学习架构与生产参考架构对照图，列出必要改动、推荐验证及本阶段暂缓项；由用户确认后再安排实现。

## Saga 后续指导顺序（2026-12-16 用户调整）

以本节覆盖历史进度条目中的“下一步”。保留已有业务代码，由用户手动操作，每次只推进一个小步骤。

1. 明确正常路径的状态含义、推进条件和下一步动作（用户已表示理解，非实现验证）。
2. 补齐补偿路径：哪些明确失败需要释放、何时等待补偿确认（已提供规则指导，非实现验证）。
3. 明确超时与重启恢复：区分未知结果和明确拒绝，规定重试及查询方式（已提供规则指导，非实现验证）。
4. 明确终态规则：何时可以COMPLETED/FAILED，如何处理重复或迟到结果（已提供规则指导，非实现验证）。
5. 规则梳理完成后，再将已有代码逐项对应到规则，列出缺口，保留可复用实现（源码映射已完成，非运行验证）。
6. 按缺口继续实现协调逻辑（已实现已发布命令超时扫描与重发，用户报告本地预留场景验证通过）。

Outbox V2迁移文件已由2026-12-16只读检查确认存在；用户对数据库迁移确认步骤反馈“ready now”，按上下文记录用户报告就绪，未提供原始查询结果、助手未独立查库。规则及代码映射已覆盖，开始指导首条reserve命令Outbox写入。资金操作剩余专项验证仍为按用户要求暂缓，不记为通过。

## 当前进度

用户反馈超时重发练习 works，记录为用户报告本地预留场景验证通过。只读确认DepositSagaWorker在local每10秒扫描，OutboxRepository对已发布至少30秒且仍匹配Saga等待阶段的预留、扣款、释放命令清空published_at。原发布器复用同一命令ID和payload重发。本次未独立运行服务或测试，扣款回执超时、释放回执超时未单独验证。Saga设计总结已反映现有实现。

用户要求继续实现已发布命令未收到业务回执的恢复。指导在deposit OutboxRepository新增requeueTimedOutCommands，按发布超过30秒和当前Saga状态/命令类型匹配，将原记录published_at置空。DepositSagaWorker在local每10秒调用并记录重新入队数量，原Publisher复用相同命令ID和payload重发。用户本地暂停transfer消费者后提交新请求，通过同一Outbox ID的发布时间前进验证重发，恢复transfer后观察Saga继续。实现与验证待用户反馈，助手未修改业务代码或运行服务。此前补偿演示运行结果未单独提供。

2026-12-18 用户对释放回执步骤回复done。只读确认deposit守卫更新及监听已保存；运行结果未提供。当前手动练习：在local调试DepositSagaWorker调用prepareCapture前挂起线程，仅匹配新键deposit-release-demo-001。发起20 CNY新存款，断点处调用已有prepareRelease模拟扣款前明确拒绝，观察RELEASING_FUNDS后恢复线程，再以同Saga ID检查transfer预留RELEASED及deposit Saga FAILED并保留拒绝原因。用调试器触发，无需新增公开接口或修改实现。运行结果待反馈。之后继续超时/恢复实际路径。

2026-12-18 用户要求继续。只读确认release命令/结果队列绑定及CaptureAndReleaseFundsListener已保存，未提供运行输出。当前指导deposit新增markFailedAfterRelease单条UPDATE，匹配RELEASING_FUNDS、原funds.release.v1命令及无未取消合同，保持原failure_reason；复用结果监听器读取funds.released.v1。由用户在local重启并核对监听器。下一步用新Saga手动触发扣款前的明确拒绝，在完整路径验证RELEASED和FAILED。助手未执行服务或测试。

2026-12-18 用户对prepareRelease步骤回复done。只读确认deposit事务、状态守卫、合同取消及命令写入已保存。当前小步新增命令队列transfer.funds.release.v1与结果队列deposit.funds.release.results，绑定funds.release.v1/funds.released.v1。复用原事务型CaptureFundsListener作为CaptureAndReleaseFundsListener，按事件类型选择已有captureFunds/releaseFunds，保留commandId结果去重与同事务存储；现有发布器回传结果。用户先重启deposit再重启local transfer并检查队列和消费者。下一步deposit在释放确认后标记FAILED，再触发新Saga的补偿。未执行代码、服务或测试。

2026-12-18 用户在激活步骤后要求下一步。只读确认CaptureFundsResultListener及完成/激活代码已保存，用户未提供COMPLETED/ACTIVE查询输出。进入补偿练习：仅在CREATING_DEPOSIT接受明确拒绝，和prepareCapture竞争同一状态；同事务记录原因、进入RELEASING_FUNDS、取消可选PENDING合同并写funds.release.v1到Outbox。该步骤仅添加deposit本地事务及释放命令写入，复用相同capture/release负载结构。等待匹配释放确认后才FAILED，扣款结果未知时继续等待。用户编译；下一步接ReleaseFunds路由、消费和回执，再用新Saga演示明确拒绝。未提出新增公开取消接口，未运行服务/测试。

2026-12-18 用户对CaptureFunds处理步骤回复done。只读确认transfer事务监听器及deposit的funds.captured.v1回执路由已保存，未提供实际扣款或队列输出。当前指导在deposit新增CaptureFundsResultListener，按原capture Outbox命令和CAPTURING_FUNDS守卫更新COMPLETED，并同事务将PENDING合同改ACTIVE及设置activated_at。两项均提交后成功；合同行缺失或状态不符则抛异常回滚并由消息重投。为精简成功路径，不另提交ACTIVATING_DEPOSIT检查点。用户在local重启并查询同Saga的COMPLETED/ACTIVE，结果待反馈。之后做补偿等剩余路径。助手未执行服务或测试。

2026-12-18 用户对CaptureFunds入队步骤回复done。源码确认capture路由、查询及定时工作已保存，未提供实际状态/队列输出。当前指导先在deposit声明durable quorum队列deposit.funds.capture.results，绑定banking.events的funds.captured.v1，为后续激活监听器保存结果；现有预留监听器只收预留结果。然后transfer新增local CaptureFundsListener，在同事务查原结果、复用captureFunds并保存funds.captured.v1。相同命令重发已存结果，不再扣款；异常传播并回滚。先重启deposit建立路由，再重启transfer，观察预留CAPTURED和结果消息Ready。下一步deposit消费扣款回执，激活合同并完成Saga。助手未执行服务或测试。

2026-12-18 用户对prepareCapture步骤回复done。只读确认状态条件更新、PENDING合同写入、CaptureFunds Outbox及服务事务已保存。当前指导新增capture路由（banking.commands按funds.capture.v1绑定durable quorum transfer.funds.capture.v1），查询CREATING_DEPOSIT的Saga ID并由local DepositSagaWorker每5秒调用已有prepareCapture。已有等待Saga启动后也会处理；单条失败记录日志并保留待处理状态。用户观察同Saga的PENDING、CAPTURING_FUNDS及队列Ready消息。运行未确认。下一步transfer消费capture并存储扣款结果。助手未执行代码、服务或测试。

2026-12-18 用户对deposit V3步骤回复done。只读确认大写V3及合同表SQL符合指导，迁移查询结果未提供。当前指导用户新增DepositSagaService.prepareCapture及仓库操作：条件更新CREATING_DEPOSIT→CAPTURING_FUNDS以认领Saga，读取该Saga，再插入PENDING合同和funds.capture.v1 Outbox（commandId、sagaId、accountId、initiatorSub、eventType）。三项写入同事务，重复调用状态条件更新零行，任一插入失败回滚。用户编译，尚未接入触发器或capture路由。下一步给CaptureFunds建立路由并接入处理CREATING_DEPOSIT的触发点，随后继续transfer扣款。助手未运行迁移、服务或测试。

2026-12-18 用户对deposit接收预留回执步骤回复done。只读确认监听器及带原命令匹配的状态UPDATE已保存，当次状态查询结果未提供。当前小步为创建deposit-service的V3__create_deposit_contract.sql：saga_id为主键及本地Saga外键，记录发起人、金额、币种、期数、PENDING/ACTIVE/CANCELLED、创建与实际生效时间。每Saga一份合同，生效时间在扣款确认后填写。用户重启并在deposit_db核对Flyway V3，迁移结果待反馈。下一步把PENDING合同、CAPTURING_FUNDS状态及CaptureFunds Outbox命令放在同一个deposit事务。助手未运行服务或测试。

2026-12-18 用户对简化发布器回复done。源码确认transfer已有两个定时循环和共用发送确认，用户未提供队列输出。当前一步：deposit监听deposit.funds.results，将匹配的funds.reserved.v1推进至CREATING_DEPOSIT，将明确拒绝funds.reserve.rejected.v1记为FAILED并保存原因。新增仓库单条UPDATE，同时匹配RESERVING_FUNDS和Outbox原ReserveFunds命令ID、Saga ID、类型；重复或迟到回执更新零行。仅在local启用监听。用户重启后查询同一笔Saga状态，创建待生效合同是下一步。未运行服务或测试，确认待反馈。

2026-12-18 用户要求简化transfer Publisher。只读确认两项预留结果仓库操作已保存，Publisher目前仍只有原转账循环，新增的Consumer导入未使用。替换此前回调方案：两个定时方法各持有直观的读取、发送、确认后标记流程；仅共用sendAndConfirm处理RabbitMQ发送和确认。用户手动替换方法并重启local transfer，观察deposit.funds.results的Ready消息，发布未验证。下一步仍是deposit消费结果并推进Saga。

2026-12-18 用户对结果队列步骤回复done。只读确认deposit配置已声明banking.events、deposit.funds.results和两个绑定，RabbitMQ输出未提供。当前小步：transfer现有OutboxRepository增加findPendingFundsResults及markFundsResultPublished，使用command_id作为消息ID；现有OutboxPublisher共用发送与确认循环，两类待发消息独立定时读取并更新各自的表，继续发往banking.events。用户在local重启transfer后观察deposit.funds.results的Ready消息，正常预留结果是funds.reserved.v1；Saga此时仍等待deposit消费。运行待反馈，助手未执行。下一步deposit消费并推进这一笔存款。

2026-12-18 用户对ReserveFunds监听步骤回复done，记录用户报告完成，未给出具体SQL结果。只读确认transfer监听器已经保存，local下从transfer.funds.reserve.v1读取并调用现有handle。当前按一笔存款继续：在deposit现有SagaRabbitTopologyConfig增加一个Declarables，复用durable direct banking.events，声明quorum队列deposit.funds.results并绑定funds.reserved.v1和funds.reserve.rejected.v1。用户重启deposit后检查RabbitMQ队列和绑定；下一步将transfer已存结果发布到队列。未执行服务、消息或测试。

2026-12-18 用户要求跳过重发测试，减少中间细节，顺着一笔存款理解Saga。只读确认markPendingForReplay及调用已保存，重发专项测试按用户要求跳过，不记为通过。以业务交接组织后续手动步骤：deposit发送ReserveFunds，transfer预留并存结果，deposit收到成功后创建待生效合同、请求扣款，确认扣款后激活。先接transfer消费，推后结果发布细节；使用现有队列transfer.funds.reserve.v1和现有handle。在local运行下用户用已有排队命令的Saga ID观察transfer_db里的结果，成功时期待funds.reserved.v1。当前只提供监听器指导，源码落地与运行待反馈，助手未运行服务或测试。下一步是把结果送回deposit，继续可观察的业务交接。

2026-12-18 用户反馈拒绝重放测试passed。只读确认ReserveFundsServiceTest中存在该测试及funds.reserve.rejected.v1，记录用户报告通过，助手未运行。当前指导用户在FundsCommandResultRepository新增markPendingForReplay，按command_id只对已标记发布的结果把published_at置空；handle在旧结果Saga ID匹配后调用。复用现有拒绝重放测试，重放前模拟已发布，重放后核对同一结果仍存在且published_at为空。仅准备原结果重发，结果发布器及消费者未接入，下一步添加发布器所需仓库操作。测试结果待反馈。

2026-12-18 用户对余额不足拒绝实现回复done。只读确认ReserveFundsException继承ResponseStatusException并返回422，reserveFunds在写前抛出、noRollbackFor和handle捕获类型一致；本地事件名保存为funds.reserved.rejected.v1，与此前约定的funds.reserve.rejected.v1不同，指导改正字符串。当前复用TransferServiceIntegrationTest的createAccount和NOT_SUPPORTED事务模式，指导用户添加并运行一个集成测试。用随机账户10.00尝试预留20.00，调用返回后按commandId核对拒绝结果已经提交；将余额提高到100.00，重复同一命令，核对返回原持久化结果且该账户没有预留。finally仅清理该测试的结果、预留和账户。结果待反馈，助手未执行测试或修改业务代码。通过后继续结果的重投与RabbitMQ接入，其他资金专项检查仍暂缓。

2026-12-18 用户回复done，只读确认handle已有READ_COMMITTED事务且reserveFunds首参为sagaId。当前仅做余额不足分支：新增继承ResponseStatusException的ReserveFundsRejectedException保留422，reserveFunds在写预留前抛出，仅该方法对该异常设置noRollbackFor。handle捕获该类型，在同一事务中保存funds.reserve.rejected.v1及failureReason，成功仍保存funds.reserved.v1。旧结果查询保留，数据库错误继续回滚。先编译，本次未执行测试；下一小步验证首次余额不足时无预留但有结果、同命令余额增加后仍重放拒绝。其他明确拒绝及RabbitMQ接入后续完成。

2026-12-18 用户对成功命令处理步骤回复done。只读确认服务、按commandId查询原结果及成功结果插入已存在。保存源码有两处差异：handle缺少@Transactional，导致预留与结果写入可能分别提交；reserveFunds首参传commandId，应传sagaId，否则后续capture/release按Saga ID找不到预留。本次指导用户补handle的READ_COMMITTED事务并改正首参，保留commandId用于结果去重，用户保存并编译。当前未独立编译或验证回滚，拒绝持久化延至修正之后，尚未接入消费者。

2026-12-18 用户回复done。只读确认V7文件已为大写，FundsCommandResult及仓库查询/插入已保存。模块编译按用户反馈记录，未独立执行或查库。当前指导用户新增ReserveFundsCommandService.handle，先按commandId找原结果，核对Saga ID后返回；首次调用复用reserveFunds，只接受RESERVED并存funds.reserved.v1，其中payload含eventType、commandId及sagaId。服务用现有READ_COMMITTED事务，成功预留和结果插入一起提交，异常或主键冲突须传播并回滚。当前读取旧结果尚不重新安排发布，明确业务拒绝仍由reserveFunds抛出。先编译，之后补拒绝持久化及重放发布，再接RabbitMQ消费者；本次未运行编译或测试。

2026-12-18 用户反馈V7检查正常，记录为用户报告，无原始查询结果。只读确认SQL内容符合指导，但保存文件为小写v7开头，项目未发现自定义前缀。请用户核对transfer_db中version 7的script/success，缺少记录时改成大写V7、重启并复查。当前新增FundsCommandResult和FundsCommandResultRepository，复用reservation包的JdbcTemplate模式，按command_id查Optional，普通INSERT保存JSONB结果，主键冲突交由服务事务回滚，避免覆盖原结果。用户手动编译；尚未接入监听器、发布器或资金事务。下一步接收侧服务协调同一命令的处理与结果重放，随后再接消息。

2026-12-18 用户要求继续。只读核对transfer迁移最高为V6；现有outbox_event要求transfer_id非空且引用transfer_record，预留成功或拒绝均没有对应转账记录。指导用户新增V7__create_funds_command_result.sql，以command_id为主键保存Saga ID、结果类型和JSONB结果，并用created_at/published_at支持同一记录作为Saga结果Outbox。拒绝也可存储；Saga ID不加外键。先只应用迁移，在transfer_db核对Flyway V7成功；用户尚未反馈结果，助手未改业务代码或运行服务/迁移。下一步实现按command_id读取和保存结果，接消费者前确保重复消息重放原结果，成功资金修改与结果同一事务提交。

2026-12-16 收工检查点：用户反馈发布验证as expected并明确今天停止，明天从此继续。记录为用户报告：启用调度/local后发布日志、RabbitMQ队列Ready消息、Outbox.published_at非空及Saga仍RESERVING_FUNDS符合预期；未提供原始日志/SQL/UI，助手未独立验证。已有成功检查点另含用户报告新请求/重复请求复用、Outbox失败共同回滚测试通过。今日不再推进、不自动启动或停止服务，也不创建定时提醒。下次先读本计划，直接从transfer-service接收ReserveFunds的commandId去重及持久化结果开始：先核对当前transfer Outbox表约束并给出最小存储步骤，之后再接消费者及结果回传；不重复已完成发布指导、不提前无去重消费积压命令。后续仍需本地合同、Saga条件推进、补偿、超时恢复及终态验证。继续用户手动操作、每次一个小步骤，资金剩余专项验证及PostgreSQL TLS按此前要求暂缓。仅文档记录进度，未声称整个Saga完成。

2026-12-16 用户表示got it并继续，恢复英文小步指导。只读确认publisher正确发送到COMMAND_EXCHANGE、markPublished已保存，local profile保留，Application仍未EnableScheduling；未提供编译/发布结果。本次指导用户给DepositServiceApplication加EnableScheduling import/注解，仅在应用运行配置的Program arguments加--spring.profiles.active=local，不写入全局YAML/测试参数，然后编译重启。定时器会发布之前已保存的待发命令，无需重复插入或新建请求；约5–10秒后核对Published event日志、目标Saga的Outbox.published_at非空、banking-lab vhost的transfer.funds.reserve.v1有Ready消息，Saga仍RESERVING_FUNDS。已有多条待发会一并发送，不能要求队列恰好1条；目前尚无消费者。结果待用户反馈，助手未编译/启动/发布/查库，不记为发布通过。下一步准备transfer接收侧的安全幂等处理及持久化结果，不提前无去重地接资金消费者。

2026-12-16 用户请求用中文解释OutboxPublisher，本次仅解释、不推进新的实现步骤。只读确认deposit OutboxPublisher已复制并正确引用SagaRabbitTopologyConfig.COMMAND_EXCHANGE，markPublished也已保存，修正此前缺失记录；未提供编译/运行结果。讲解读取最多20条待发、local profile与启用调度前提、initialDelay/fixedDelay（上次执行结束后间隔）、JSON/稳定messageId/PERSISTENT、独立CorrelationData与5秒确认、ack与unroutable return分别检查、成功标记、异常停止本批重试及中断标记。强调broker接收不等于资金完成；发送成功后标记前崩溃可重复投递，因此接收端须幂等，command ID与每次发送确认关联不同。当前保存Application仍无EnableScheduling，未将发布记为启用或通过。原下一步仍为用户编译确认后启用调度及运行local profile，再核对队列/Outbox/Saga；助手未执行。

2026-12-16 用户反馈topology all are good，记录用户报告exchange/queue/binding正常，无原始UI证据；只读确认SagaRabbitTopologyConfig的durable direct banking.commands、quorum queue transfer.funds.reserve.v1及funds.reserve.v1绑定一致。markPublished在当前保存源码仍缺失，DepositServiceApplication也无EnableScheduling，deposit无publisher。本次指导用户补存markPublished，再将既有transfer OutboxPublisher复制到deposit.outbox：改package、导入SagaRabbitTopologyConfig、exchange改为COMMAND_EXCHANGE；保留原消息id/payload、PERSISTENT、每次发送独立CorrelationData、5秒等待ack及returned检查、错误保持未发布及中断恢复。保留@Profile("local")和@Scheduled，不在本步启用调度；先编译，结果待反馈。下一小步启用调度并仅在应用运行配置激活local，测试默认不激活publisher，再验证队列收到命令/published_at非空/Saga仍RESERVING_FUNDS。发布是至少一次，标记失败可能重复发送原命令；后续消费去重仍必须。助手未编辑业务代码、启动服务或发布消息。

2026-12-16 用户反馈RabbitMQ连接检查good, works as expected，记录用户报告rabbit health正常，未提供原始响应；只读确认deposit rabbit依赖/YAML已存在且与transfer本地设置一致。保存源码markPublished仍缺失，继续记录待补，不误报已实现。当前小步指导用户新增deposit.messaging.SagaRabbitTopologyConfig：durable direct exchange banking.commands、durable quorum queue transfer.funds.reserve.v1，按routing key funds.reserve.v1绑定；仅reserve路由，不提前声明capture/release/results。由deposit先声明接收队列以允许transfer消费者未启动时暂存，命名标明未来transfer消费。用户重启deposit，在localhost:15672的banking-lab vhost核对exchange、queue、binding；预期队列为空/无消费者，尚无publisher，不发送命令或改变Saga状态。结果待反馈。下一步补齐markPublished并接带确认/returns检查的publisher；不得提前标记发布。助手只维护文档，未修改业务代码/启动服务/操作broker。

2026-12-16 用户对markPublished/编译步骤反馈done，记录用户报告完成；但只读保存源码仍仅有insertReserveFunds/findPendingOutboxEvents，无markPublished，不记该方法已落地/验证。已提醒用户保存上一方法，publisher接入前须再核对。当前小步：deposit pom加现有transfer同款spring-boot-starter-rabbitmq，在现有spring节点下加rabbitmq：localhost:5672，用户名/密码复用现有RABBITMQ_USER:banking_app和RABBITMQ_PASSWORD:rabbit，vhost=banking-lab，connection-timeout=3s，correlated confirms、publisher returns及template mandatory。用户重载Maven、重启deposit-service，GET /actuator/health核对components.rabbit.status=UP以验证实际连接；当前仅配置指导，结果待反馈。尚无Saga拓扑、publisher或资金消费者，不将启动/健康等同于消息发送成功。下一小步建立持久化Saga命令exchange/queue/binding，之后带确认发布，接入前补齐markPublished。助手未改业务代码/配置、运行服务或调用接口。

2026-12-16 用户要求Move on please；只读确认PendingOutboxEvent及findPendingOutboxEvents已存在且与指导一致，未提供独立编译/运行结果。本次唯一业务指导为在现有OutboxRepository新增markPublished(UUID commandId)：按id且published_at IS NULL更新CURRENT_TIMESTAMP；重复标记不重写时间。用户编译检查，落地/编译待反馈。当前不调用、不手工修改实际待发命令，不改变Saga状态。未来publisher仅在broker确认且无unroutable return后调用，超时/错误保持待发；broker发布确认不等于预留完成。下一小步准备RabbitMQ依赖/连接，再逐步建立持久化队列绑定与带确认的publisher。助手只维护文档，无业务修改或编译/测试执行。

2026-12-16 用户反馈rollback测试passed，记录用户报告通过、无原始测试输出，助手未执行。只读确认DepositSagaIntegrationTest存在、无测试@Transactional、真实Outbox插入后抛异常并断言Saga/命令计数为0，符合上一小步设计。当前只指导用户在deposit.outbox新增PendingOutboxEvent(UUID id,String eventType,String payload)及OutboxRepository.findPendingOutboxEvents()：查询published_at IS NULL，按created_at/id排序，LIMIT 20，将JSONB转文本读取并保留原id/payload；不生成新commandId，不改发布时间或Saga状态。用户编译检查，源码落地/编译结果待反馈。下一步再补发布后的标记及RabbitMQ发布准备，实际标记仅能在broker确认且没有不可路由返回后进行；发布成功不等于业务确认。资金专项验证仍按用户要求暂缓，未独立确认端到端。助手只维护文档，未修改业务代码或运行检查。

2026-12-16 用户对新请求/重复HTTP请求检查反馈as expected，记录用户报告202、RESERVING_FUNDS、一条Saga/命令及重复复用符合预期，未提供原始响应/SQL，助手未独立执行。下一小步指导在deposit pom加现有transfer同款spring-boot-starter-test，新增DepositSagaIntegrationTest（MOCK web环境，无测试@Transactional）。复用transfer的MockitoSpyBean故障注入：先真实insertReserveFunds，再抛运行时异常；调用真实Service/数据库，断言测试专属initiator的Saga和Outbox均为0，finally仅清理该随机测试身份的数据。该测试用于发现服务事务遗漏/分离导致的部分提交，不增加业务校验。用户运行命名测试，预期现有实现通过，结果待反馈；真实SQL错误前/写入后两种故障覆盖范围不同，本次模拟本地写入后提交前失败。确认后再继续Outbox发布准备；资金专项验证仍暂缓。助手未改业务代码、运行测试或修改数据库。

2026-12-16 用户对startDeposit接入及编译步骤反馈done，按上下文记录用户报告完成/编译；只读确认OutboxRepository已构造器注入，首次insert成功后调用insertReserveFunds再返回，READ_COMMITTED事务及原重复请求分支仍在。当前指导用户重启deposit-service，用Alice有效token、新Idempotency-Key=deposit-outbox-001（若已用换新值）、既有账户00000000-0000-0000-0000-000000000001及20.00 CNY请求POST /api/deposits，预期202/RESERVING_FUNDS。在deposit_db以响应Saga ID LEFT JOIN查询outbox，预期一行、funds.reserve.v1、payload.commandId与Outbox.id相同且published_at为空；用完全相同身份/键/请求体再发并重查，预期同Saga ID、同command ID、仍一行。运行结果待反馈，未视为通过；命令尚未发布、资金尚未触发。既有旧Saga不补发，使用新键。成功/重复落库确认后下一小步验证Outbox失败时Saga回滚，之后再接发布；暂缓资金专项验证仍不恢复。助手未运行HTTP/SQL/测试或修改业务代码。

2026-12-16 用户对OutboxRepository新增及编译步骤反馈done，按上下文记录用户报告完成/编译，未提供原始输出；只读确认仓库及insertReserveFunds与指导一致，startDeposit尚未接入。下一小步用户给DepositSagaService构造器注入deposit.outbox.OutboxRepository，并仅在insertIfAbsent(saga)成功分支调用insertReserveFunds(saga)后返回；保留现有READ_COMMITTED @Transactional及重复请求分支，不捕获/吞掉Outbox错误。两次写入复用同一数据源事务，Outbox插入失败应回滚新Saga；该行为尚未实测。当前只要求编译，下一步用新请求键验证一条Saga/一条命令、重复请求复用，后续验证失败回滚。既有旧Saga不会被本次改动自动补命令。助手未修改业务代码、执行测试/编译/查库。

2026-12-16 用户对V2迁移确认步骤回复ready now，记录为用户报告就绪，非独立验证。本次指导仅新增deposit.outbox.OutboxRepository及insertReserveFunds(DepositSaga)：复用JdbcTemplate/jsonb_build_object模式，保存funds.reserve.v1，UUID同时作为Outbox.id与payload.commandId，含eventType、sagaId、accountId（取sourceAccountId）、initiatorSub、数值amount、currency。一个新逻辑命令只生成一次ID；重发读取原行，不能再次调用插入方法生成新ID。暂不接Service、不发MQ；用户编译模块检查，尚未反馈编译或持久化结果。下一步将首次Saga插入和命令写入接在startDeposit同一现有事务，重复HTTP请求仍返回原Saga；之后验证落库、重复请求及事务回滚，不以编译代替原子性验证。助手未修改业务代码、执行编译/测试或查库。

2026-12-16 用户要求继续，完成最后一项源码映射：deposit现有V1 Saga/V2 Outbox结构、请求创建与查询可复用；尚无deposit_contract存储/创建取消激活、Saga条件UPDATE、资金结果消费/关联去重、消息发布及重启恢复。状态名称存在于CHECK约束不等于流程已实现。后续成功路径须本地PENDING合同与capture命令同事务、ACTIVE与COMPLETED同事务；补偿本地取消与release命令同事务、确认release后才FAILED；实现时不强制每个本地中间状态独立提交。规则/已有代码映射完成但端到端仍未实现、未验证。恢复实现前当前唯一手动动作：在deposit_db查询flyway_schema_history的version='2'，预期success=true；若记录不存在则用户启动/重启deposit-service使Flyway执行并重查，失败则提供错误而非重写迁移。结果待反馈；助手仅维护文档，未改业务代码/执行迁移或测试。确认后下一小步新增deposit OutboxRepository保存funds.reserve.v1命令，再与startDeposit首次插入事务接入；后续按既定规则逐步补消息、合同、补偿及恢复。

2026-12-16 用户要求继续，本次对应captureFunds/releaseFunds。只读确认两方法均有READ_COMMITTED事务及账户行锁；capture读取已存金额，已CAPTURED直接返回，否则通过仅允许RESERVED的SQL更新状态并在同事务扣减账面余额；release对已RELEASED直接返回，仅允许RESERVED→RELEASED且不改余额。对应成功路径确认capture后前向激活、补偿路径确认release且本地合同取消/不存在后FAILED；资金状态不是Saga终态，超时不自动release。保留现有方法及SQL，不增加验证。缺口仍为稳定command ID的结果记录/重放、资金修改与结果Outbox同事务及deposit端匹配回执/条件推进；成功capture后消息丢失须重试并重放，不能再次扣款或改发release。未执行测试或修改业务代码，不将源码审查记为验证通过。下一小步对应deposit端本地合同创建/取消/激活、状态推进与恢复的剩余缺口，完成映射后恢复协调逻辑实现。

2026-12-16 用户要求继续，本次只对应transfer-service.reserveFunds。只读确认READ_COMMITTED事务、账户行锁、本人约束、已有Saga预留的参数匹配重放、可用余额扣除活动预留及RESERVED插入；预留不修改账面余额。保留资金逻辑，不增加校验。现有replay返回当前预留记录，不等于按command ID持久化原始命令结果；明确拒绝目前抛异常，未保存可重放拒绝。消息接收、命令结果记录及Saga资金结果Outbox尚未接入；未来成功路径须资金操作与结果保存同本地事务，重复命令重放原结果，明确拒绝持久化而临时错误重试，不把所有异常转为业务拒绝。当前releaseFunds失败分支已是ResponseStatusException/409（源码检查更新，旧笔记的IllegalStateException描述已过时），未重新执行或确认专项测试，仍按用户要求暂缓。下一小步对应captureFunds/releaseFunds及条件状态变更，之后再对应本地合同、协调和恢复缺口。助手未修改业务代码或执行测试/服务。

2026-12-16 用户要求继续，开始逐项对应已有代码，本次仅初始请求/RESERVING_FUNDS。只读确认Controller从JWT取身份；startDeposit在本地事务中插入初始Saga；Repository以(initiator_sub,idempotency_key)冲突去重，重复请求比较账户及金额并返回原Saga；GET按本人过滤。保留这些实现。缺口：首次插入成功尚未同事务保存ReserveFunds命令，尚无命令发布、结果消费或恢复逻辑；状态不会因仅有请求记录而推进。V2__create_outbox_event.sql已存在，含本地Saga外键、UUID主键、JSONB及(saga_id,event_type)唯一约束，但迁移是否已应用未报告。HTTP请求键防止重复创建Saga；未来稳定command ID防止消息重试重复处理，两者不可混淆。未改业务代码、运行测试或启动服务。下一小步对应transfer-service的reserveFunds，区分资金操作幂等与持久化结果重放，再继续后续代码映射。

2026-12-16 用户要求继续，进入终态规则：COMPLETED须对应资金已确认CAPTURED且同Saga合同已ACTIVE；FAILED仅允许明确预留拒绝且无预留/扣款，或已确认RELEASED且本地合同取消/不存在、没有capture。等待回执、补偿未完成、超时或重试耗尽均不能伪造终态；capture后激活待恢复不FAILED。结果须匹配Saga、原命令及当前允许阶段，状态推进需原子条件约束；已处理重复或已被后续事实覆盖的旧结果不重做动作。终态不被普通重放自动重开；若FAILED后出现真实CAPTURED等矛盾事实，记录冲突并核对/处置，不静默丢弃或自动改终态。规则指导现已覆盖四项，但未对应或验证代码；下一小步从初始请求/RESERVING_FUNDS开始对应已有实现，不推倒重写。

2026-12-16 用户要求继续，进入超时/重启恢复规则。本练习优先采用重发原命令、接收方重放已持久化结果，不先增加状态查询API。超时表示结果未知，保持当前状态，不自动补偿/FAILED；跨服务重试复用原Saga ID、command ID及业务参数，接收方已处理时返回已记录成功或拒绝结果，不重复资金操作，不能仅丢弃重复命令而不恢复结果传递。重启后依据持久化Saga状态、命令及结果恢复：RESERVING重试reserve，CAPTURING重试capture，RELEASING重试release并完成本地取消；CREATING/ACTIVATING重试对应本地幂等动作。Outbox发布成功不是业务成功；扣款已成功而结果丢失时再次capture只重放结果，不再次扣款或发release。重试长期失败保持待处理且可见，不伪造终态。下一步终态规则，之后才对应已有代码；当前未实现恢复机制。

2026-12-16 用户反馈正常状态转换已理解并要求继续。本次只补偿规则：预留命令明确拒绝且确认无预留可FAILED；已预留且确认未capture的后续业务拒绝，取消本地PENDING合同（如有）、记录原因并进入RELEASING_FUNDS，同本地事务保存释放命令。发送释放命令不代表补偿完成，须本地取消完成/无合同且收到对应释放成功确认才FAILED。释放暂不可用或结果未知保持RELEASING_FUNDS，不因重试次数耗尽标记FAILED。已capture后激活失败留待前向恢复，不通过release退款；超时本身不触发补偿。下一步专门梳理超时/重启恢复；尚未进入代码对应或修改业务实现。

2026-12-16 用户明确调整顺序为先补规则、再对应已有代码、最后实现协调，保持手动及每次一个小步骤。已更新上述优先顺序。本次只梳理正常路径：RESERVING_FUNDS等待预留成功；CREATING_DEPOSIT等待本地待生效合同创建；CAPTURING_FUNDS等待扣款成功；ACTIVATING_DEPOSIT等待合同激活；COMPLETED表示已确认扣款且合同已激活。跨服务成功结果确认后才推进对应状态，命令发出不等于操作成功。补偿、超时恢复、完整终态规则及代码对应尚待后续逐步完成；不继续Outbox实现。

2026-12-16 用户表示已理解Saga工作流并要求继续。恢复deposit Outbox迁移步骤：指导用户新增V2__create_outbox_event.sql，复用transfer已有结构，以saga_id引用本地deposit_saga，增加(saga_id,event_type)唯一约束，保留JSONB payload、发布时间及未发布索引。用户重启deposit-service后在deposit_db核对flyway_schema_history中version=2且success=true；结果尚未报告，助手未创建业务文件或执行迁移。之后添加reserve命令Outbox写入及与首次Saga创建的原子事务；当前旧Saga不会因此自动补发命令。

2026-12-16 用户在V2迁移指导发出前要求先解释两个服务的真实工作流及Saga如何采用，暂不继续代码步骤。需讲清deposit-service为编排者/存款合同及Saga状态所有者，transfer-service为账户/预留/扣款所有者；跨服务使用RabbitMQ命令/结果，各自业务状态、消费去重及Outbox写入在本地事务内。成功路径为reserve→本地pending contract→capture→本地activate；capture前明确拒绝补偿release，未知结果重试/查询，capture后向前恢复。当前仅HTTP请求/状态及资金方法已实现，消息链未接入、V2尚未由用户报告创建，不能描述为端到端完成。说明后回到deposit Outbox迁移步骤。

2026-12-16 用户反馈SQL日志/GET步骤结果符合预期，未提供具体日志、状态码或响应；按上下文记录用户报告正常，助手未执行。只读确认GET映射、Service按initiatorSub过滤及Repository查询已实现。继续消息与协调阶段，剩余资金验证按用户要求暂缓，API边界/越权/幂等专项结果仍未独立确认。下一步用户新增deposit-service Flyway V2__create_outbox_event.sql：本地Saga外键、UUID消息主键、event_type、JSONB payload、创建/发布时间及未发布索引；结构复用现有transfer Outbox模式，命令也使用该存储。重启后核对V2迁移成功；随后新增Outbox Repository，并在startDeposit首次插入成功时同事务保存funds.reserve.v1命令，发布及消费随后接入。当前尚未创建V2或发送命令。

2026-12-16 用户提供首次存款响应体：Saga ID=2e517a31-0ded-484f-9580-8660ed6c7dfa，Alice sub=07dfa160-f341-4d62-8375-a2cda263c8d7，来源账户00000000-0000-0000-0000-000000000001、金额20.00 CNY、期限12月、状态RESERVING_FUNDS、failureReason=null、请求键deposit-demo-001。证据为用户粘贴响应体，未提供HTTP状态码，助手未调用接口或独立查库；不得继续沿用上一轮示例1000及111账户。下一步用户添加DepositSagaService.getDeposit，复用findById并按initiatorSub过滤，无记录或非本人均404；Controller新增GET /api/deposits/{id}，从JWT读取sub。编译重启后GET上述实际Saga ID，预期200及相同记录。消息尚未接入，状态暂不推进。

2026-12-16 用户提供解码后的Alice JWT payload：aud包含deposit-service/notification-service/transfer-service/account，iss为本机banking-lab，azp=banking-lab-cli、preferred_username=alice。已核对声明与配置一致，未验签、未证明接口认证成功。iat至exp为5分钟，exp为2026-12-16 16:03:59 +08:00；过期需新token。下一步用户启动/重启本地DepositServiceApplication，在Postman以原始encoded access token调用POST http://localhost:8084/api/deposits，Idempotency-Key=deposit-demo-001，JSON使用既有Alice账户ID及amount=1000.00。预期202、生成Saga ID及RESERVING_FUNDS，当前仅持久化请求、消息未接入。实际HTTP及落库结果待反馈，助手未执行。

2026-12-16 用户对补齐控制器注解及编译步骤反馈done，按上下文记录用户报告编译完成；只读确认@RestController、@RequestMapping及@PostMapping均已存在，助手未执行编译或HTTP请求。下一步用户在本机Compose Keycloak（localhost:18080）的banking-lab realm，为现有banking-lab-cli dedicated scope添加Audience mapper：custom audience deposit-service，client audience空、access token开、ID token关，保留现有其他服务audience。通过原Postman Authorization Code+PKCE获取新Alice access token，在本地检查aud包含deposit-service；不要求粘贴完整token。随后启动/重启deposit-service并进行首个POST，当前token及接口运行结果未验证。

2026-12-16 用户对POST控制器及编译步骤反馈done，按上下文记录用户报告编译完成；只读确认validation依赖、DepositController方法主体存在，但类遗漏@RestController、@RequestMapping("/api/deposits")，方法遗漏@PostMapping，当前源码不会注册该HTTP入口，不能记为接口完成。下一步用户补齐三个注解及import后编译；Keycloak audience配置及真实POST联调随后继续。助手未修改业务代码、未编译或调用接口，运行持久化仍未验证。

2026-12-16 用户对JWT配置及编译步骤反馈done，按上下文记录用户报告编译完成；只读确认resource-server依赖、issuer及deposit-service audience存在，SecurityConfig实际位于deposit.saga.security包，仍在应用扫描范围，配置与transfer一致。助手未运行。下一步用户添加已有项目同款validation starter，在saga包创建DepositRequest（sourceAccountId、amount，必填及NUMERIC(18,2)正数约束），新增DepositController POST /api/deposits：已认证JWT提供initiatorSub，必填Idempotency-Key头限制1–64字符，调用startDeposit并返回202与Saga。校验集中在HTTP入口，服务不重复校验；用户编译后再配置Keycloak audience并进行真实请求，当前未验证HTTP及运行持久化。

2026-12-16 用户对DepositSagaService及模块编译步骤反馈done，按上下文记录用户报告编译完成；只读确认startDeposit及findByRequestKey已实现，助手未编译，运行持久化尚未验证。下一步为HTTP入口准备JWT认证：复用transfer-service已有spring-boot-starter-security-oauth2-resource-server依赖及SecurityConfig（仅改包名），deposit配置相同本机Keycloak issuer及deposit-service audience。用户先编译；随后新增控制器，从已验证JWT读取发起人，再配置/核对Keycloak token audience并验证请求。不接受请求体中的用户身份；当前未新增业务代码、未运行服务。

2026-12-15 用户要求next；只读确认DepositSagaRepository已具备insertIfAbsent及findById，源码与上一步指导一致，编译结果未明确报告、助手未执行。下一步用户添加findByRequestKey(initiatorSub,idempotencyKey)，新增DepositSagaService.startDeposit事务：构建CNY/12个月/RESERVING_FUNDS记录，插入成功返回；同请求键冲突则读取原Saga，同账户且金额数值相同返回原记录，否则409。依靠数据库唯一约束处理竞争，不增加重复空值/金额校验；本步仅持久化请求，预留命令及Outbox仍待后续。用户运行模块compile，剩余资金操作验证继续按要求暂缓。

2026-12-15 用户对DepositSaga记录与编译步骤反馈done，按上下文记录用户报告编译完成；只读确认9字段record与既有V1表匹配，助手未编译。下一步用户在同包创建DepositSagaRepository，使用已有JdbcTemplate模式，提供insertIfAbsent（按initiator_sub/idempotency_key冲突DO NOTHING并返回是否插入）及findById(UUID)；字段映射完整，时间戳使用表默认值。用户运行deposit-service模块compile；数据库读写尚未验证，随后补请求键查询及创建Saga流程。剩余资金操作检查按用户要求继续暂缓。

2026-12-15 用户明确要求跳过其余validation并继续，按用户授权调整Saga子步骤：暂缓剩余资金操作检查/测试及20测报告与源码不一致的核实，保留待验证状态，不记为资金操作阶段全部完成。进入deposit-service请求与持久化进度阶段。只读确认模块目前只有应用入口、配置及deposit_saga V1表；下一步用户创建saga/DepositSaga.java记录（id、initiatorSub、idempotencyKey、sourceAccountId、amount、currency、termMonths、status、failureReason），运行模块compile。随后添加持久化及创建请求流程，初始状态RESERVING_FUNDS；本步不新增校验，不代写业务代码或执行。

2026-12-15 用户报告rejectsReleaseAfterCapture passed，但只读确认当前保存的测试要求ResponseStatusException/409，releaseFunds条件更新失败仍抛IllegalStateException；报告与源代码不一致，不能记录20测已验证通过。下一步先将releaseFunds已有!released分支异常改为ResponseStatusException/409（不新增校验），保存后重跑指定rejectsReleaseAfterCapture及整类预计20测。助手未修改业务代码、未执行测试；反向capture-after-release仍待下一步。

2026-12-15 用户明确反馈重复capture步骤passed，按上下文记录整类19测由用户报告通过；只读确认重复扣款测试存在，助手未运行。下一步先新增rejectsReleaseAfterCapture：预留1000并capture后，release应返回409、余额仍500、落库仍CAPTURED。当前releaseReserved已限制RESERVED，但服务失败分支仍抛IllegalStateException，预期新测试在异常类型处失败；先由用户运行确认，再将该已有分支改为409，不添加额外校验。反向capture-after-release、独立事务回滚及并发验证随后继续。

2026-12-15 用户对capture精简及整类测试步骤反馈done，按上下文记录为用户报告18测通过，未提供原始输出、助手未执行。只读确认captureFunds已调用私有checkReservationOwner且保留事务、重放与条件更新；releaseFunds仍使用原合并检查。下一步用户新增repeatingCaptureDoesNotDebitTwice：1500预留1000，同Saga连续capture两次，返回相同CAPTURED、余额始终500、落库CAPTURED；运行整类预计19测，结果待反馈。状态互斥、独立事务回滚及并发验证仍待完成。

2026-12-15 用户再次要求精简captureFunds校验以突出业务流程。只读确认captureReserved及captureFunds已实现，未运行测试、用户尚未报告18测通过。当前不存在重复金额/余额/币种校验；建议仅将与releaseFunds重复的账户归属、预留账户及发起人匹配提取为一个私有方法，使capture主流程清楚，同时保留CAPTURED重放和条件更新失败409。由用户手动重构，再运行现有整类测试；不新增业务抽象、不修改业务代码。

2026-12-15 用户明确报告capture占位测试failed（未提供失败详情），结合只读确认返回null的占位与测试存在，按预期失败继续指导，助手未运行。下一步用户新增captureReserved(UUID)条件更新RESERVED→CAPTURED，并实现captureFunds事务：锁账户、读取预留、合并归属/账户匹配、已CAPTURED重放；条件转换失败409，随后按已存金额扣减balance，二者同事务提交；不重复金额/可用余额校验。运行整类18个测试，结果待反馈。重复扣款、互斥状态、回滚及并发验证仍待完成；当前release更新失败仍为IllegalStateException，后续互斥状态测试需覆盖。

2026-12-15 用户对重复释放及迟到预留验证反馈done，按上下文记录整类17个测试由用户报告通过，助手未执行。下一步进入captureFunds：用户添加captureFunds(UUID sagaId, UUID accountId, String initiatorSub)占位返回null及capturesReservedFunds测试，余额1500预留1000后capture应余额500、返回及落库CAPTURED、活动预留合计0。先运行新单测观察预期assertNotNull失败，再实现同事务扣款及状态转换；当前尚未实现capture。

2026-12-15 用户对15测步骤反馈done，按上下文记录整类15个测试由用户报告通过；助手只读确认归属/账户匹配合并条件已加入，但更新失败分支仍为IllegalStateException，待改为409。下一步新增重复释放及释放后迟到reserve两个测试，确认均保持RELEASED、余额不变且预留不会重开；预期整类17个测试通过。之后进入captureFunds；并发与服务事务边界独立验证仍待完成。

2026-12-15 用户反馈done并要求继续。只读确认releaseFunds已恢复@Transactional，但账户归属/预留账户匹配仍未加入，失败更新仍抛IllegalStateException；不能记录为所有修复完成或14测通过。下一步用户新增同一用户的两个账户场景：Saga预留A，以B请求释放应403且A预留保持RESERVED；先观察当前实现未抛异常，再在已读账户/预留后、已释放重放前加入一个合并归属/匹配条件，失败返回403；条件更新失败改409。运行整类预计15个测试；结果待反馈。重复释放与迟到预留验证随后继续。

2026-12-15 用户提出校验过多影响理解，要求保持流程简单。已只读审查当前releaseFunds：已精简为空值/归属/状态检查较少的版本，但同时遗漏方法@Transactional和预留与锁定账户的匹配/归属约束；不能将此版本视为安全完成。建议将格式/必填校验集中到未来HTTP/MQ入口（当前入口尚未实现，不默认已校验），保留事务、账户归属/预留匹配、重复释放与SQL状态转换约束；可用条件UPDATE失败返回409替代重复的Java状态检查。当前确认通过仍为13个测试，14个测试结果未报告；不修改用户业务代码。

2026-12-15 用户对releaseFunds占位测试反馈done，按上下文记录为已观察预期assertNotNull失败（未提供原始输出，助手未执行）；只读确认占位方法与测试存在。下一步用户添加FundsReservationRepository.releaseReserved(UUID)条件更新RESERVED→RELEASED及updated_at，并实现releaseFunds事务：先锁账户并校验归属，再读取并核对Saga的账户/发起人；已RELEASED直接返回，CAPTURED等非RESERVED状态409；成功释放不改变balance，也不要求账户仍ACTIVE。运行整类14个测试，结果待反馈；重复释放、释放后迟到预留及并发验证随后推进。

2026-12-15 用户对请求冲突与归属测试反馈done，按上下文记录整类13个测试由用户报告通过，助手未执行。下一步进入releaseFunds补偿：用户新增releaseFunds(UUID sagaId, UUID accountId, String initiatorSub)返回null的占位方法及releasesFundsWithoutChangingBalance测试；先预留1000，再释放，检查RELEASED落库、余额仍1500，并用新Saga预留全部1500证明资金恢复可用。运行单测预期assertNotNull失败，之后实现事务及状态转换；释放/扣款实际功能尚未实现。

2026-12-15 用户对新增可用余额不足及同Saga重复预留测试反馈done，按上下文记录整类11个测试由用户报告通过；助手只读确认测试内容，未执行。下一步补充同Saga改金额应409且原预留保持1000，以及非本人账户预留应403且无记录的两个场景，预期整类13个测试通过。之后进入releaseFunds补偿操作；金额边界与并发仍待验证。

2026-12-15 用户报告reserveFunds实现后整类9个测试全部通过；助手只读核对了服务逻辑，未运行测试。下一步用户新增两个集成测试：先预留1000后以新Saga再预留600（余额1500）应422且无新记录、余额不变；同一Saga重复预留1000应返回同一记录且总预留仍1000。预期整类11个测试通过，结果待反馈。请求冲突、金额边界、权限及并发专项验证、释放与扣款尚未完成。

2026-12-15 用户报告FundsReservationRepository编译完成。只读检查发现该类导入Repository但缺少@Repository注解，下一步先补齐以供Spring注入；再为AccountRepository添加lockAccount(UUID)，实现FundsReservationService.reserveFunds的READ_COMMITTED事务，锁账户后校验归属、重放参数、账户状态/币种/金额和可用余额，保存RESERVED且不更新balance；重复插入后读取并核对原请求。用户运行整类TransferServiceIntegrationTest（现有9个测试），结果待反馈。尚未独立验证新增逻辑、幂等与并发场景。

2026-12-15 用户对reserveFunds占位实现的预期失败步骤反馈done，按上下文记录为用户报告已观察assertNotNull失败，未提供原始输出且助手未执行测试。只读确认FundsReservation记录及返回null的服务已存在。下一步先新增FundsReservationRepository，提供findBySagaId(UUID)及insertIfAbsent(FundsReservation)，以saga_id冲突DO NOTHING返回是否插入；用户先编译确认。reserveFunds仍保持占位，成功预留测试尚未通过；随后实现账户锁、校验及事务协调。

2026-12-15 用户截图显示TransferServiceIntegrationTest整类8个测试全部通过，包含预留资金拒绝、正常转账、幂等、授权及回滚；证据为IDE测试结果截图，非助手执行。下一步用户在reservation包新增FundsReservation记录及FundsReservationService.reserveFunds接口的最小占位实现，并在现有测试类新增成功预留场景（余额1500，预留1000，余额保持1500且保存RESERVED记录）。先运行该测试，预期占位返回null导致断言失败，再逐步实现事务、锁定账户及余额校验；预留业务目前尚未实现。

2026-12-15 用户明确反馈改为MOCK后的预留资金单测passed，按用户报告记录该场景通过（余额1500、预留1000、转账600返回422且余额不变）；助手未执行测试。下一步运行整个TransferServiceIntegrationTest，确认正常转账、幂等、授权及回滚等原有场景仍通过，再添加预留业务操作。整类测试、并发及释放/扣款仍待验证。

2026-12-15 用户提供实际堆栈：TransferServiceIntegrationTest在ApplicationContext初始化时失败，SecurityConfig.securityFilterChain缺少HttpSecurity。只读确认测试使用WebEnvironment.NONE而安全配置无条件加载Servlet过滤器链，根因为测试环境与安全配置不匹配。此前done不足以证明已经观察到预留资金断言的预期失败，现将该断言验证状态纠正为未确认。下一步用户仅将测试改为WebEnvironment.MOCK，重跑预留资金单测；不修改生产安全配置。只读确认预留汇总实际写在TransferRepository且TransferService已调用，余额改造的运行结果仍待验证；助手未执行测试。

2026-12-15 用户对预留资金拒绝转账测试反馈done，按上下文视为已观察预期失败（未提供原始输出，助手未运行测试）；只读确认测试存在，生产代码仍只检查总余额。下一步用户在AccountRepository添加sumReservedAmount(UUID)，仅汇总RESERVED行且无行返回0；TransferService在现有账户锁与事务内以balance减预留额校验转账金额。用户运行TransferServiceIntegrationTest验证新场景及原有行为，结果待反馈；并发和释放/扣款场景尚未验证。

2026-12-15 用户对transfer-service V6迁移检查反馈done，按用户报告记录通过；只读确认funds_reservation脚本存在，未独立查询数据库。下一步先在现有TransferServiceIntegrationTest增加预留资金场景：余额1500、RESERVED1000、转账600应422且余额不变；运行单测，预期当前实现因未扣除预留而未抛异常。先核对该预期失败，再指导修改余额校验；助手不代写或运行测试。资金预留/释放/扣款方法仍未实现。

2026-12-15 用户对deposit_saga的Flyway V1迁移检查反馈done，按用户报告记录通过；只读确认本地V1脚本内容存在，助手未独立检查数据库或迁移历史。下一步用户在transfer-service新增V6__create_funds_reservation.sql，使用saga_id唯一标识预留，记录账户、发起人、金额、币种及RESERVED/CAPTURED/RELEASED状态；通过现有本地运行配置启动更新后的transfer-service并验证V6迁移。当前尚无资金预留业务操作，普通转账尊重预留的改造也未开始。

2026-12-15 用户对deposit-service启动及数据库健康检查反馈done，按用户报告记录通过，助手未独立请求接口。只读确认JDBC/驱动及数据源配置已存在；下一步用户添加Flyway依赖，编写独立数据库的V1__create_deposit_saga.sql，保存CNY/12个月存款请求及Saga状态，通过重启日志、表结构和flyway_schema_history验证。尚未执行迁移；账户预留表及业务逻辑仍未开始。

2026-12-15 用户对Saga独立数据库及登录检查反馈done，按用户报告记录deposit_app/deposit_db创建和连接通过，助手未独立查询。只读确认deposit-service已注册到根Maven模块，当前仅webmvc/actuator依赖。下一步用户添加JDBC/PostgreSQL驱动、配置本机8084及localhost:15432/deposit_db，通过DEPOSIT_DB_PASSWORD传入密码，手动启动并检查Actuator数据库组件UP；应用连接及启动尚未验证，Flyway迁移随后单独推进。

2026-12-15 用户对Saga第一步反馈done，按上下文记录deposit-service骨架及编译由用户报告完成；助手未独立执行编译，运行行为未验证。下一步用户在现有Compose PostgreSQL创建独立deposit_app角色和deposit_db数据库，并通过TCP以该角色验证连接；尚未配置应用数据源、依赖或迁移。PostgreSQL TLS继续暂缓。

2026-12-15 用户明确要求先开展固定期限存款Saga手动练习，已确认新增deposit-service、独立数据库、由deposit-service协调及RabbitMQ/Outbox方案；PostgreSQL TLS暂缓且不标记完成。练习范围与检查点见[saga-exercise.md](saga-exercise.md)。下一步用户手动创建deposit-service最小Maven模块并编译；助手仅维护文档和提供指导，尚未创建业务代码、运行编译或启动服务。后续逐步验证资金预留/释放/扣款、补偿、消息去重及重启恢复。

2026-12-14 已按用户要求在Kong HTTPS文档末尾追加TLS 1.3完整单向握手详解，按步骤标明本地文件、网络消息、运行时数据、验证主体及失败边界；区分CA签名、SAN、CertificateVerify、Finished和记录AEAD验证，说明本次实际TLS版本未从日志确认。PostgreSQL仍未推进。

2026-12-14 用户进一步要求复习文档解释每步的必要性和原理，而非只列操作。已为Kong HTTPS文档全部11步补充原因、机制及省略后果，重点拆分Windows hosts解析与Postman CA信任，说明可信CA公钥验证证书签名、服务器公钥验证握手证明，以及系统/应用信任库不等于必须手动安装Windows根证书。仍暂停PostgreSQL练习。

2026-12-14 用户要求先完善Kong HTTPS复习文档，暂不继续PostgreSQL TLS。已扩展docs/practise recap/enable-https-on-kong.md，保留原流程图并补充①—⑪的输入、输出、文件用途、验证主体及验证边界，新增TLS握手时序图和结果状态表；Postman不信任CA负向测试仍未确认。下一步由用户复习确认后再恢复PostgreSQL TLS。

2026-12-14 用户在指导启动Compose transfer-service及依赖后提供Alice账户JSON，按上下文确认经本地Kong HTTPS携带JWT的账户查询成功（未提供原始状态码）。此前503疑似后端未运行，未通过日志独立确认根因。Kong TLS主练习完成；Postman不信任CA负向结果仍待确认。下一步本地PostgreSQL TLS，先沿用lab-ca签发独立postgres服务器证书，SAN包括localhost与postgres，分别覆盖宿主机Spring Boot及Compose/Kubernetes短服务名；之后配置数据库SSL并以JDBC verify-full验证。尚未更改数据库配置。

2026-12-14 用户要求继续，未明确反馈Postman关闭CA信任的负向结果，保留待验证。下一步复用本人账户查询请求，仅将入口改为https://banking-lab.local:18443，使用本地Compose Keycloak签发且包含transfer-service audience的有效用户JWT，验证200及本人账户数据。无需重新配置OAuth回调或切换到Kubernetes令牌；业务HTTPS结果尚未反馈。

2026-12-14 用户实际DNS输出确认banking-lab.local解析127.0.0.1；之后按用户报告，Postman开启SSL验证、信任lab-ca.crt、无Token请求HTTPS /api/accounts获得预期401。本地Kong HTTPS正向连接与curl错误主机名拒绝已通过；Postman移除CA后的不信任验证、携带有效Token的业务HTTPS请求尚未验证。下一步临时关闭Postman自定义CA信任（SSL验证保持开启），确认请求因证书链不受信任失败，再恢复CA确认401。

2026-12-14 用户实际curl输出确认https://localhost:18443被证书主机名不匹配拒绝，负向验证通过。下一步用户手动在Windows hosts映射banking-lab.local至127.0.0.1，在Postman CA Certificates信任lab-ca.crt并保持SSL验证开启，访问本地Kong已存在的/api/accounts路径（不带令牌预期401）。尚未验证Postman。

2026-12-14 用户实际curl输出确认Compose Kong HTTPS18443成功：--cacert信任本地CA，Schannel明确验证banking-lab.local主机名并收到Kong HTTP404 no Route matched。此前revocation unknown通过仅本次请求--ssl-revoke-best-effort允许缺失吊销信息解决，未使用--insecure；404属于路由层，非TLS失败。下一步手动以localhost访问验证主机名不匹配被拒绝；Postman信任及业务HTTPS请求尚未验证。

2026-12-14 用户实际Compose ps确认Kong 3.9.1 healthy，HTTP18000及HTTPS18443映射已发布；仅此不能证明TLS握手及证书验证成功。下一步用户以Windows curl.exe --cacert指定本地CA、--resolve映射banking-lab.local:18443到127.0.0.1并直接访问HTTPS，检查TLS验证及HTTP响应。尚未设置Postman信任或Windows hosts。

2026-12-14 用户提供Windows证书目录清单，确认kong.crt、kong.key、lab-ca.crt已复制。下一步手动在Compose .env添加BANKING_TLS_DIR，在kong配置证书只读目录挂载、SSL_CERT/SSL_CERT_KEY、8443 ssl监听及主机18443端口，验证配置后仅重建kong。尚未启动HTTPS或验证客户端信任。

2026-12-14 用户实际输出确认kong.crt通过CA链、serverAuth用途及banking-lab.local主机名验证，SAN包含DNS:banking-lab.local。下一步用户将kong.crt、kong.key和公开lab-ca.crt复制至Windows用户目录的.banking-lab/tls，CA私钥留在WSL；之后配置Compose证书挂载及HTTPS监听。尚未启用HTTPS。

2026-12-14 用户提供lab-ca.crt实际摘要：subject/issuer均为Banking Lab Local CA，有效期2026-12-14至2027-12-14，确认CA证书已生成；私钥保护及CA扩展尚未独立检查。下一步用户在WSL创建Kong服务器私钥、CSR和扩展文件，签发SAN=DNS:banking-lab.local、用途serverAuth的90天证书，再验证信任链及主机名。尚未配置Docker Kong或客户端信任。

2026-12-14 用户实际输出确认Ubuntu WSL OpenSSL 3.5.5可用。下一步手动在WSL用户目录~/banking-lab-tls生成带口令保护的本地根CA私钥和自签名CA证书（CA:true、keyCertSign/cRLSign），核对证书摘要。尚未生成或信任证书，也未配置Kong HTTPS。

2026-12-14 用户要求仅选典型TLS场景，并确认继续：先本地Docker Kong HTTPS，再Spring Boot连接PostgreSQL并验证服务器证书及主机名，最后迁移Kubernetes/Helm。暂不扩展其他组件或mTLS/Service Mesh。只读确认Compose Kong 3.9.1目前仅HTTP，主机18000映射8000；尚未生成证书或修改运行配置。下一步用户检查WSL OpenSSL工具。通知查询归属/边界验证及其他补漏仍保留待确认，不因TLS专题开始而标记完成。

2026-12-13 用户在显式Host检查后反馈works，按用户报告Kong通知路由匹配已恢复，推测此前Host不匹配但未提供具体输出不作根因定论。下一步在Postman固定Host banking-lab.local，验证无Token401、Alice/Bob正确audience令牌200且仅本人记录，认证后size0返回400；对照集群MySQL已知收件人记录，不能凭双空列表证明隔离。通知查询完整收尾仍待本轮明确反馈。

2026-12-13 用户通过Kong通知请求收到no Route matched with those values，尚未进入后端/JWT阶段。下一步核对显式Host banking-lab.local与实际Ingress对象（namespace/class/host/path/backend），先用无Token curl验证路由匹配时应转为401；若仍无路由再检查KIC同步事件。通知Kong链路尚未通过，不重启应用。

2026-12-13 用户报告query-v2重新构建部署后通知接口works，按用户报告直连检查通过（未提供具体状态码）。旧JAR构建问题通过重新package并构建新tag后消失。下一步用户创建31_notification-service-ingress.yaml（独立Ingress banking-notification，host banking-lab.local、路径/api/notifications、backend notification-service:8083、复用banking-jwt/banking-rate-limit），apply后通过Kong28000验证有效用户Token200、无Token401。应用Deployment/Service/ConfigMap仍Helm管理，Ingress沿用外部YAML管理；尚未配置该路由。

2026-12-13 用户提供重新package后的jar tf输出，确认NotificationController、NotificationPageResponse及SecurityConfig三类已包含。下一步用户构建notification-service:query-v2，导入节点containerd，Chart改tag query-v2并helm upgrade；新Pod Ready后重新建立18083服务转发，验证无Token401、有正确用户Token200。旧Pod专属18084隧道随替换失效，不复用；尚未部署验证。

2026-12-13 新证据：只读查看本地target/notification-service-0.0.1-SNAPSHOT.jar最后修改时间为12月8日，Controller/SecurityConfig为12月13日；jar tf确认旧JAR不含NotificationController、SecurityConfig、NotificationPageResponse或spring-security库。Dockerfile直接COPY target/*.jar，因此旧打包产物是query-v1遗漏新功能的明确构建链风险及当前最强解释，未直接检查Pod内JAR。下一步用户先mvn package（非compile）并jar tf验证新类，然后构建新标签query-v2/import/Helm升级，勿仅重启旧镜像。

2026-12-13 用户报告确切Pod新端口测试无认证仍404（尚未取得原始请求输出），与当前SecurityConfig预期401不符。下一步以curl.exe显式无Authorization GET18084核对，再从该Pod复制/app/app.jar只读检查是否包含NotificationController.class及security/SecurityConfig.class；优先验证镜像构建产物是否完整，不先重启或修改安全规则。根因未确认。

2026-12-13 用户实际输出确认notification Helm revision2 deployed、Deployment1/1、Pod notification-service-695d66d979-7kvp2运行query-v1，imageID sha256:761631a1a9981eb18ad82b7d3e4bd5c15d401da642b42c2cfd061fa51aa9add2。404根因仍未定位；tag正确不证明包内最新Controller，manifest digest与运行imageID不同不直接认定不匹配。下一步对该确切Pod新建18084端口转发，分别无Token及有效Token GET通知以排除旧隧道/目标错误；若仍404再查实际镜像内编译注解和映射。

2026-12-13 用户报告通知GET返回Spring404。只读确认当前Controller已有@GetMapping、包扫描范围正确、Chart tag为query-v1，但实际release/Pod镜像尚未提供。下一步用户核对helm status及Pod实际image/imageID，并确认GET实际URL18083与port-forward目标；尚未定位，不盲目重启或重建。Kong未新增，集群查询验证暂停于排障。

2026-12-13 用户要求继续，notification helm upgrade/Pod/镜像输出未提供，不标记部署通过。下一步用户核对Ready及镜像query-v1，再port-forward集群notification Service到18083，以实际集群Keycloak新Token验证GET通知200、无Token401及Alice/Bob归属；本机18083区别本地8083。Kong路由尚未新增。

2026-12-13 用户实际输出确认notification-service:query-v1 linux/amd64已导入Kubernetes节点containerd。下一步用户将notification Chart image.tag改query-v1，lint后helm upgrade现有release（--server-side=false --wait），核对Pod Ready及Deployment镜像。尚未升级验证，之后先直连集群服务验证JWT查询，再新增Kong通知路由。

2026-12-13 用户确认notification Helm渲染输出中可见三个JWT配置，按用户报告通过；本地边界及集群Keycloak audience仍未单独反馈。下一步用户package notification模块、构建query-v1 linux/amd64镜像、经cmd二进制管道导入desktop-control-plane containerd并核对；尚未构建或升级release。镜像导入后再改Chart tag及helm upgrade。

2026-12-13 用户要求继续准备迁移，本地通知边界测试未明确报告通过，保留待确认。只读核对notification Helm config遍历模板与现有Secret/探针；下一步用户在values.config添加JWT issuer、集群JWK地址及notification-service audience，lint/template验证。暂不改镜像tag或upgrade，Keycloak实际集群令牌audience亦需核对；准备完成后构建导入新镜像再部署。

2026-12-13 用户报告补注解后本地通知查询Alice/Bob响应符合预期，按用户报告通过；未提供具体items，不能单凭空列表证明身份隔离。下一步手动验证无Token401、有效Token分页越界400、size1分页/hasNext，并以本地MySQL已知recipient_sub/event_id对照用户结果验证归属。通过后迁移notification Helm JWT设置及镜像，再配置Kong路由。尚未进行本轮边界验证。

2026-12-13 只读检查发现NotificationController.getNotifications遗漏@GetMapping及其import，当前无法注册GET处理方法，编译不能发现该缺失。Service分页实现和SecurityConfig符合指导。下一步用户补注解，编译重启本地8083，以包含notification-service audience的用户Token访问通知接口，确认200分页响应；之后进行身份隔离/分页边界验证。尚未验证运行。

2026-12-13 只读确认NotificationResponse及Repository本人过滤/稳定排序/参数化分页与UTC转换已按指导创建，未独立编译。下一步用户创建NotificationPageResponse、Service.getNotifications（long offset、size+1判断hasNext、最多返回size条）、Controller GET /api/notifications（JWT sub、page>=0、size1..100、默认0/10）；原消费事务保持。编译与本地运行结果待验证。

2026-12-13 用户确认新用户access token可见transfer-service和notification-service两个audience，按用户报告通过。下一步手动创建NotificationResponse record及Repository.findByRecipientSub(recipientSub,limit,offset)：参数化SQL按recipient_sub过滤、created_at DESC/event_id DESC稳定排序、MySQL DATETIME按既有UTC约定转Instant、金额字符串。后续Controller从JWT提取sub并校验分页，Service通过多取1条给hasNext；本步尚未编译或运行。

2026-12-13 用户要求继续，上一轮health/无令牌401尚未明确报告。下一步在当前本地应用使用的Keycloak realm banking-lab中，为banking-lab-cli dedicated scope增加Audience mapper（custom audience notification-service，access token开启，ID token关闭），保留transfer-service原audience；重新以Authorization Code+PKCE获取用户access token并本地解码核对aud，不修改transfer-service服务账户令牌。此项尚未验证，后续迁移需同步实际集群Realm及导入配置。

2026-12-13 只读确认notification JWT Resource Server依赖已加入，未收到compile明确结果。下一步用户配置本地issuer及notification-service audience，创建SecurityConfig（无状态Bearer、仅GET通知认证、health匿名、其余拒绝），编译启动并验证health200、无Token通知路径401。通知Controller尚未创建，401仅证明过滤器保护；Keycloak audience配置与有效令牌验证随后进行。未改Kubernetes。

2026-12-13 开始通知本人分页查询补漏，只读确认notification表已有recipient_sub和(recipient_sub,created_at)索引，现有服务仅消费入库、尚无HTTP查询/安全配置，pom无JWT Resource Server依赖。下一步用户先添加spring-boot-starter-security-oauth2-resource-server并compile；之后配置issuer/notification-service audience与SecurityFilterChain，再实现以JWT sub过滤的分页查询。先本地验证，尚未改Kong或Helm。查询按事件实际recipient_sub归属，不假定转账发起人即通知接收人。

2026-12-13 用户确认Kubernetes Redis缩容停机时账户GET仍200、transfer保持Ready，恢复后缓存重新写入，按用户报告通过。Redis核心接入/授权与降级练习完成；60秒TTL及hit日志逐项结果此前未明确提供，保留待确认。按原补漏顺序下一项为通知本人分页查询（JWT/audience、Kong路由、越权），继续先本地Docker/Spring Boot验证再镜像及Helm迁移。risk短暂503根因仍未知。

2026-12-13 用户报告重试转账成功且在Kubernetes Redis看到缓存记录，按用户报告确认集群缓存写入；此前risk503自行恢复但根因未知，不标记修复。下一步手动将非Helm管理的Redis Deployment临时scale0，等待Pod消失，通过Kong以Alice令牌GET本人账户应200且transfer保持Ready，随后scale1恢复并确认缓存重新写入；用于验证可选缓存故障降级与health策略。尚未执行此轮验证。

2026-12-13 用户确认集群GET账户成功但POST转账返回Risk service authentication or call failed 503。该消息同时覆盖OAuth2取令牌及risk HTTP调用异常，根因未定位，不建议盲目重启。下一步用户重现后提供transfer/risk各Pod近期日志及Pod状态；GET成功不证明Redis命中，原集群缓存验证保留待完成。只读检查源码取令牌与risk调用均有超时，当前catch未显式记录异常，若日志不足再补最小诊断日志。

2026-12-13 用户实际输出确认transfer新Pod 1/1 Running、0重启，Deployment镜像banking-lab/transfer-service:redis-v1。未提供helm输出，不单独确认release状态。下一步用户进入Kubernetes Redis认证CLI，DEL单个Alice缓存键，通过现有Kong入口以Alice令牌GET账户，核对JSON和TTL以证明应用接入集群Redis；不以Pod Ready推断缓存正常。集群cache及故障降级验证尚未完成。

2026-12-13 用户实际输出确认transfer-service:redis-v1已导入desktop-control-plane的k8s.io containerd（linux/amd64）。只读确认Chart Redis主机/端口/超时/健康策略及Secret引用已配置，image.tag仍local。下一步用户改tag为redis-v1，lint后helm upgrade（沿用--server-side=false），核对Pod Ready和实际镜像；Recreate会短暂中断。部署与集群缓存业务验证尚未完成。

2026-12-13 用户要求继续，Helm lint/template结果尚未明确报告。下一步用户package transfer模块并构建新标签redis-v1镜像，按现有Docker Desktop kind节点desktop-control-plane流程经cmd二进制管道导入containerd，检查镜像存在；保留旧local镜像。构建/导入尚未验证，之后核对Chart再升级，当前未部署。

2026-12-13 用户报告上一轮归属保护、Redis停机降级及恢复均符合预期，按用户报告通过，未独立执行；此前cache hit/TTL未单独提供输出，仍待明确。按已确认本地先行顺序返回Kubernetes迁移，当前只读Chart尚无Redis设置。下一步用户在transfer Chart增加redis:6379及超时、Secret引用、关闭Redis健康贡献避免可选缓存影响现有整体health就绪；仅lint/template，镜像重建导入与helm upgrade随后进行。

2026-12-13 用户要求继续，未明确提供cache miss/hit/TTL验证结果，保留未确认。下一步手动验证Alice缓存已存在时Bob访问Alice账户404；停止Compose Redis后Alice本人请求仍200并有缓存失败日志，之后启动Redis恢复并核对新请求及缓存写入。测试直接访问本地8081，不经过Kong/Kubernetes；健康端点可能DOWN与业务fallback分开判断。上述测试尚未报告通过。

2026-12-13 只读确认AccountService已加入cached非null才返回，源码修正完成；下一步用户启用该类DEBUG日志、重启本地应用，进入Compose Redis认证CLI清除单个Alice缓存键，以Alice令牌请求验证miss写入JSON/TTL、第二次请求hit日志及TTL不刷新、停止请求65秒后TTL=-2。这些运行结果尚未验证；归属保护与Redis停机降级随后验证。

2026-12-13 按用户要求只读检查AccountService/Controller/Repository：已移除通用RedisTemplate、缓存miss先判null、读写缓存异常捕获且DB操作在catch范围外、TTL60秒、Controller正确调用Service且余额仍查DB。主要修正正确；反序列化JSON字面null仍可能返回空响应，建议cached非null才返回。未运行编译或测试，实际缓存命中/过期/归属/降级仍待手动验证。

2026-12-13 用户反馈works后只读审查发现当前AccountService偏离示例：同时注入两类RedisTemplate、使用通用模板、get(...).toString()在缓存miss时NPE、无缓存异常降级。不能据编译成功标记缓存功能通过。下一步用户删除通用RedisTemplate并替换getAccount使用StringRedisTemplate、先判null、仅缓存读写捕获DataAccessException/JacksonException；随后本地重新编译启动并验证首次miss，尚未通过。

2026-12-13 只读确认AccountRepository已有existByIdAndOwnerSub（实际命名无s，返回Boolean），尚未收到独立编译输出。下一步手动创建AccountService，沿用该方法名，先DB归属校验，再StringRedisTemplate与Jackson3 JSON读写、60秒TTL，仅捕获缓存操作的DataAccessException/JacksonException回退；Controller账户信息接口改走Service，余额接口保留Repository。新增代码编译及运行结果待用户反馈。

2026-12-13 用户提供本地Spring Boot Actuator实际输出：redis7.4.12、db、rabbit及整体UP，确认应用到Docker Redis连接认证成功，未实现缓存。下一步用户在AccountRepository增加existsByIdAndOwnerSub数据库归属查询并编译；随后AccountService先归属校验，再Redis账户基本信息读写（60秒TTL）、异常回退DB。余额及转账校验继续直接数据库。此方案主要用于学习，缓存命中仍有数据库授权查询，不声称消除DB访问。

2026-12-13 用户明确调整Redis练习顺序：先Docker Compose基础设施、Spring Boot本地application配置、连接及缓存/降级验证，通过后才迁移Kubernetes/Helm；此前Helm配置建议暂缓部署。用户要求继续，本地Compose健康未提供具体输出，不作独立验证结论。下一步用户在transfer application.yaml的spring下添加Redis localhost:16379、密码环境变量REDIS_PASSWORD、connect/read各500ms；IDE运行配置设置密码，启动后通过本地Actuator redis组件UP验证。此时保留Redis健康贡献用于连接诊断；Kubernetes可选缓存就绪策略留迁移阶段处理。

2026-12-13 用户报告Redis依赖添加后BUILD SUCCESS，按用户报告编译通过。下一步手动修改transfer Helm values及Deployment模板：redis:6379、connect/read各500ms、redis-secret/password引用；禁用Redis健康贡献，避免当前/actuator/health就绪探针因可选缓存故障摘除服务。先lint/template验证，尚不upgrade；后续业务代码负责降级并验证连接及故障场景。

2026-12-13 用户提供Redis Pod内认证redis-cli ping的实际PONG输出，确认该连接认证成功；尚未验证transfer到Redis的Service连接。下一步用户手动为transfer-service添加spring-boot-starter-data-redis并执行模块compile；之后通过现有Helm Chart配置连接与Secret引用，再实现账户基本信息缓存。依赖添加、编译与应用接入尚未验证。

2026-12-13 用户报告Redis Secret创建和元信息检查成功，按用户报告通过。下一步手动创建30_redis.yaml：单副本Deployment、ClusterIP Service、引用redis-secret、关闭RDB/AOF、不设PVC、128mb/allkeys-lru与256Mi容器限制、认证PING探针；rollout及PONG待用户验证。应用尚未接入Redis，三个应用仍通过Helm管理。

2026-12-13 用户提供kubectl实际输出：transfer/notification各1副本Available，risk2副本Available；banking-lab所列Deployment、StatefulSet、Service无Redis。尚未提供helm list结果，不据此独立确认release状态。下一步用户创建Redis本地Secret文件并apply，仅查询Secret元信息验证；Redis按缓存用途部署单副本Deployment和ClusterIP Service、不持久化，沿用现有基础设施YAML管理方式，三个应用继续Helm管理。尚未创建Redis资源。

2026-12-13 用户确认继续阶段八之后的补漏练习，并强调transfer-service、risk-service、notification-service由Helm管理。下一步从Redis账户基本信息缓存开始：先由用户只读检查集群现有Redis资源与Helm release，再指导部署及应用接入；三个应用的配置和部署变更通过现有Chart，不重新apply旧应用YAML。缓存不包含余额，账户归属仍由数据库校验，Redis不可用时回退数据库；具体接入尚未实施或验证。

⑧2026-12-12 按用户授权创建英文回顾 docs/practise recap/stage_08_kubernetes_helm_deployment_review.md：按整体架构、基础设施/存储、镜像、应用配置、服务发现、认证、Kong、Helm、验证排障及日常流程展开，末尾分步骤命令速查表。关键概念及重要配置片段标题加粗；根据当前文件核对risk replicas=2、Kong限流30/min、transfer Recreate及三个chart的Secret引用。仅维护文档，未运行部署或练习；阶段八学习范围完成，未验证项目仍明确保留。后续可以该文档逐节简短讲解，生产多副本和数据库专题仍在To-Do。

⑧2026-12-12 按用户要求，阶段八按本地学习范围收尾完成：基础设施/应用迁移、Kong/KIC及三个应用Helm接管已完成，全链路通过依据用户报告，risk双副本与EndpointSlice有实际输出。临时Pod DNS/health、Pod替换、探针及此前恢复/持久化未提供结果的细项不标记验证通过；不代表生产就绪。用户要求先用简短英语给出回顾结构，再逐部分展开操作步骤、概念与命令，不一次性输出全部细节。后续多副本和生产数据库To-Do继续保留，回顾时提醒但暂不展开。

⑧2026-12-12 用户要求继续，临时诊断Pod DNS/health结果未提供，不标记通过。下一步手动删除一个risk-service Pod（保留Deployment/Service），观察ReplicaSet补建、Pod名称/IP及EndpointSlice变化、Service地址保持不变；等待Deployment两个副本Available后核对端点。替换结果尚未验证；Pod IP可能重用，不承诺必定变化。

⑧2026-12-12 用户实际输出确认risk双副本Ready：10.244.0.16与10.244.0.20，同节点desktop-control-plane；ServiceIP仍10.96.133.176，EndpointSlice两个ready/serving端点。下一步临时诊断Pod通过Service进行独立HTTP连接健康请求，验证DNS/服务连通；健康响应无实例标识，不能据相同UP输出证明两Pod均收到请求或严格轮询。暂不改业务代码/日志配置；后续再演示端点随Pod替换动态更新。

⑧2026-12-12 用户要求下一步，临时Pod DNS/health结果未提供，保留待确认。下一步以risk-service双副本观察Service动态发现：用户将Helm values replicaCount改2、upgrade client-side/wait，检查两Ready PodIP、同Service ClusterIP及EndpointSlice两个ready地址；transfer URL不变，不以port-forward或连接复用请求轮询推断严格负载均衡。尚未实施或确认扩容。

⑧2026-12-12 用户实际输出验证risk Service ClusterIP10.96.133.176:8082、Pod IP10.244.0.16、EndpointSlice同PodIP/port8082 ready=true serving=true terminating=false。下一步用户临时busybox1.37.0诊断Pod中nslookup risk-service并wget健康端点，对照DNS解析ServiceIP、转发Pod；不改应用镜像或业务配置。EndpointSlice由endpointslice-controller管理，不能仅因带Helm label误判为Helm直接维护。

⑧2026-12-12 用户要求暂转Kubernetes微服务工作原理讲解，先解释Pod/Deployment、Service DNS发现、selector/EndpointSlice动态端点、连接负载均衡、Kong/KIC入口、探针/恢复/配置及职责边界。多副本实践与生产数据库专题保留后续，不自动实施扩容，不标记专题完成。

⑧2026-12-12 用户确认三个应用迁移后全链路all are good，按用户报告通过，未独立检查业务结果。开始已预约的replicas>1专题：先按组件区分无状态扩容、业务协调、状态复制；风险服务可作为首个双副本学习实验，转账Outbox需原子领取且消费去重仍必需，通知数据库连接/顺序、Kong local限流、Keycloak dev-file及有状态固定PVC限制逐项讨论。仅开始讨论，未实施扩容、未勾选整个专题完成；生产数据库专题随后进行，恢复/持久化细项仍待确认。

⑧2026-12-12 用户实际输出确认notification release revision1/chart0.1.0 deployed，risk revision3及transfer revision1均deployed；notification Pod1/1 Running AGE44h（接管未重建）。下一步迁移后全链路验证：Kong Alice令牌POST新幂等键1CNY，记录返回transfer_id，重复请求同ID200；MySQL按该ID确认唯一notification金额1CNY。尚未确认此轮业务验证；通过后再讨论用户已预约的多副本/生产数据库专题，原恢复/持久化细项仍待明确结果。

⑧2026-12-12 用户实际输出确认risk revision3与transfer revision1均deployed，notification三资源ownership为空。下一步手动helm install notification-service --take-ownership --server-side=false --wait --timeout5m，再检查三个release与notification Pod Ready；安装后21/22停止apply，Secret/基础设施仍外部管理。notification接管尚未验证，之后新转账及定向notification查询验证消费。

⑧2026-12-12 用户报告notification Helm lint/render均all are good；按用户报告通过，未独立运行。下一步用户helm list并检查notification Deployment/Service/ConfigMap ownership字段；确认无其他release管理后再安装接管。Secret仍外部管理，接管后21/22原YAML停止apply；尚未安装notification release。

⑧2026-12-12 用户要求继续，notification两模板渲染结果未提供。下一步用户创建Deployment模板，保留现有MySQL/Rabbit Secret引用、探针与资源设置，显式RollingUpdate maxSurge1/maxUnavailable0（通知消费者竞争消费、以event_id数据库去重，区别于transfer Outbox发布器）；lint/template检查三资源，再核对ownership，尚未接管。

⑧2026-12-12 只读确认notification values已创建并匹配21/22工作配置；下一步用户创建ConfigMap与Service模板，SERVER_PORT统一取service.port、config逐项quote、固定notification-service名称/selector，渲染检查后再创建Deployment含外部Secret引用。尚未lint/render验证或安装。

⑧2026-12-12 用户反馈transfer Helm状态/通过Kong访问验证works，按用户报告通过，未独立检查。只读核对21/22 notification配置，下一步用户创建infra/helm/notification-service的Chart.yaml/values.yaml/templates，保留MySQL UTC连接参数、Rabbit监听自动启动、现有Secret引用与资源限制；先metadata检查，后模板及接管，尚未安装notification release。

⑧2026-12-12 用户实际输出：transfer Pod1/1 Running（AGE47h，未因迁移重建），Deployment strategy仅Recreate。尚未提供transfer Helm release安装输出；下一步helm status确认revision1 deployed并通过Kong以Alice令牌GET本人账户200，随后开始notification-service Chart。Secret/Ingress仍外部管理，19/20停止apply。

⑧2026-12-12 用户实际输出确认risk release revision3 deployed/chart0.1.0（符合回滚历史，memory仍未提供），transfer三资源ownership为空。下一步在transfer Deployment模板strategy加入rollingUpdate:null显式清除旧设置，lint后helm install transfer-service --take-ownership --server-side=false --wait --timeout5m；检查release、Ready及strategy，仅接管三资源，19/20原YAML停止apply，Secret/Ingress外部管理。接管尚未执行验证。

⑧2026-12-12 只读确认transfer-service三模板已存在，Deployment含Recreate与预期Secret引用；未执行lint/render或集群检查。下一步用户lint、helm list、查询transfer Deployment/Service/ConfigMap ownership，尚不接管。安装前需处理live默认strategy.rollingUpdate与Recreate互斥字段（显式清除），避免客户端接管patch残留导致校验失败。

⑧2026-12-12 下一步用户创建transfer-service Deployment模板，保留envFrom应用Secret及DB/Rabbit独立key引用、现有探针与资源配置。针对尚无原子领取的Outbox publisher，练习选Recreate替代默认RollingUpdate以避免受控发布时新旧publisher重叠，明确短暂停机且不是严格单实例锁/多副本改造；replicas保持1。lint/template检查三资源后再核对ownership接管，尚未安装。

⑧2026-12-12 只读确认transfer-service values.yaml已按指导创建，config/secrets/resources存在。下一步用户创建templates/configmap.yaml（SERVER_PORT取service.port，其余config逐项quote）与service.yaml（固定transfer-service名称及app selector），helm template确认两资源；尚未创建Deployment模板或接管资源。

⑧2026-12-12 用户明确扩展Helm练习：先transfer-service再notification-service，之后再讨论多副本/生产数据库；已同意顺序调整。只读核对19/20现有配置，下一步用户创建infra/helm/transfer-service Chart.yaml/values.yaml/templates，配置参数及现有Secret名称/key入values、密码不入Chart，保持replicas1；Chart暂仅管理ConfigMap/Service/Deployment，Kong Ingress/插件及基础设施/Secret管理不迁移。risk Helm升级回滚结果仍待确认。

⑧2026-12-12 用户要求继续，Helm upgrade结果未提供；先确认history revision2 deployed与memory320Mi，再手动helm rollback risk-service 1（client-side/wait），预期产生revision3 deployed、memory256Mi。之后values恢复256Mi以与目标一致，Chart版本保留0.1.1不倒退、不立即upgrade；本地Chart与回滚release chart0.1.0版本差异明确保留。尚未确认升级/回滚通过；回滚不改本地文件或恢复数据库，ConfigMap envFrom变更仍需Pod替换。

⑧2026-12-12 用户提供实际输出：risk-service Helm release revision1 deployed、chart0.1.0，Pod1/1 Running且AGE22h，接管未触发Pod替换；接管后ownership复查尚未提供。下一步用户将Chart version改0.1.1、values内requests.memory从256Mi改320Mi（非调优建议，仅发布实验），helm lint后upgrade --server-side=false --wait，检查revision2/newPod及Deployment资源请求，再演示Helm rollback。升级与回滚尚未验证。

⑧2026-12-12 用户提供helm list无release及三个资源ownership字段为空的实际输出。此前helm list --all在用户Helm4不支持，已纠正。下一步用户先确认lint通过，再helm install risk-service本地Chart，指定banking-lab/docker-desktop、--take-ownership、--server-side=false（迁移采用客户端更新）、--wait --timeout 5m；安装后核对release、Pod及ownership。尚未安装验证；接管后停止apply16/17原始YAML，卸载release会删除接管的三资源。

⑧2026-12-12 只读确认templates含ConfigMap/Service/Deployment，Deployment参数化内容与既有配置一致；未执行lint/template。下一步用户运行helm lint，列出banking-lab现有Helm releases并检查risk-service Deployment/Service及risk-service-config的managed-by/release注解，确认未归其他release后再迁移；尚未修改集群ownership或安装Chart。

⑧2026-12-12 用户要求继续，Service渲染结果未提供。下一步用户创建templates/deployment.yaml，保留risk-service名称/selector/ConfigMap引用/探针/滚动策略，将replicas、image、port、resources参数化；用户执行helm lint及helm template检查三种资源，尚不安装或接管资源。ConfigMap envFrom更新不会自动更新现有进程环境，后续配置变更需明确触发Pod替换。

⑧2026-12-12 只读检查确认values已有jwt段、templates已有configmap.yaml，未独立运行渲染。下一步用户创建templates/service.yaml，保留risk-service固定名称、app selector与命名targetPort，port取.Values.service.port、namespace取.Release.Namespace；helm template --show-only检查。随后创建Deployment模板，再整体校验及现有资源归属迁移。尚未安装Chart。

⑧2026-12-12 只读检查发现infra/helm/risk-service已有Chart.yaml、values.yaml及templates目录，未执行用户练习或验证helm show结果。下一步由用户向values加入当前JWT配置并创建templates/configmap.yaml，使用.Release.Namespace及.Values渲染，helm template检查生成的ConfigMap与16 YAML一致；尚不安装，不变更集群资源归属。

⑧2026-12-11 用户确认完整联调all are good，按用户报告记录通过；此前提供MySQL三行分别为不同transfer_id（金额5/5/3），最新Postman ID/状态及定向查询未提供，未独立核对。下一步最小risk-service Helm Chart：先手动创建infra/helm/risk-service的Chart.yaml、values.yaml和templates目录，再逐步模板化ConfigMap/Service/Deployment并lint/template；安装前明确现有资源归属迁移，不并行用16/17原始YAML和Helm管理同一资源。回滚/Pod恢复/持久化细项仍未收到明确结果。

⑧2026-12-11 用户要求继续，未明确提供Pod恢复/持久化结果，仍待确认。下一步通过Kong完整联调：Alice新令牌、Host banking-lab.local、新幂等键转账1 CNY，确认201及重复200同ID、余额仅变化一次，并核对该transfer_id最终仅一条MySQL notification。此项及先前回滚/恢复实验尚未确认通过；之后进入最小risk-service Helm Chart及资源归属迁移。

⑧2026-12-11 用户要求继续，尚未提供risk Pod恢复/接口结果，保留待确认。下一步PostgreSQL持久化实验：记录postgres-0 UID、postgres-data PVC/PV绑定与account余额及transfer_record数量；仅删除postgres-0 Pod，等待StatefulSet补建Ready后对照同名不同UID、同PVC/PV和相同数据。暂停提交转账以便比较；不删除PVC/PV，不将本实验等同备份或节点故障恢复。持久化结果待用户验证。

⑧2026-12-11 用户要求继续，未提供回滚检查输出，回滚结果待确认。下一步手动删除明确选定的risk-service Pod，观察ReplicaSet补建不同名字/UID的Pod并恢复Ready；单副本会有短暂不可用，非滚动更新/节点故障实验。恢复后以服务令牌直连风控检查功能；Pod重建及后续PVC持久化实验均待验证。

⑧2026-12-11 用户报告已完成risk-service滚动更新步骤（done），未提供revision/环境变量输出，未独立验证。下一步rollout undo回到前一个Pod模板、等待Ready、确认LAB_RELEASE消失，再从17 YAML移除练习env块并apply同步；保留显式RollingUpdate策略。回滚仅恢复Deployment Pod模板，不恢复外部ConfigMap/Secret/数据库或本地文件；尚未验证回滚。

⑧2026-12-11 用户报告限流测试及恢复步骤all are good（未独立检查）。下一步risk-service滚动更新实验：17 YAML显式RollingUpdate maxSurge=1/maxUnavailable=0，新增无业务作用的LAB_RELEASE=v2环境变量触发Pod模板更新，观察新Pod Ready后旧Pod退出、rollout history及环境变量；完成后再演示回滚及文件同步。尚未执行/验证更新与回滚，不表示真实新镜像发布或已证明零中断。

⑧2026-12-11 用户报告Kong JWT插件绑定及无令牌/有效Alice令牌测试均符合预期，未独立检查。下一步创建28_kong-rate-limit-plugin.yaml，minute=5、limit_by=ip、policy=local，Ingress同时绑定banking-jwt与banking-rate-limit；验证同一窗口超过限额返回429及窗口重置后恢复，再将minute调回60。限流步骤尚未验证；local不提供跨Gateway副本共享计数，port-forward下IP不代表生产真实客户端IP。

⑧2026-12-11 用户反馈JWT凭证及Consumer步骤all are good（用户报告，未独立检查集群）。下一步手动创建27_kong-jwt-plugin.yaml并在24 Ingress注解绑定banking-jwt；验证无令牌返回Kong Unauthorized消息、有效Alice令牌访问成功。插件创建、绑定及运行结果尚未验证。

⑧2026-12-11 用户确认已取得当前Keycloak公钥。下一步由用户手动创建25_kong-jwt-credential.local.yaml与26_kong-consumer.yaml，将banking-lab issuer、RS256公钥凭证关联到issuer级Consumer；尚未应用验证，JWT插件也尚未绑定Ingress。

⑧2026-12-11 用户提供跨namespace资源清单：无KongConsumer，仅default/rl-day4 rate-limiting KongPlugin。保留旧插件；下一步从当前banking-lab realm获取活动RS256签名公钥，供新的KIC JWT凭证使用，尚未创建或绑定JWT插件。

⑧2026-12-11 用户报告Kong Ingress路由及通过入口访问的验证符合预期（all works）；此为用户报告，尚未独立检查。当前401由后端JWT校验提供，不能视为Kong JWT插件已生效。下一步迁移网关JWT配置：先核对共享Gateway已有KongConsumer/KongPlugin，避免重复issuer凭证，再读取当前Kubernetes Keycloak签名公钥，逐步创建凭证、Consumer、JWT插件并仅绑定banking-transfer Ingress；随后验证网关拒绝与后端授权，再配置限流。

⑧用户确认Kong旧release已升级至revision2 deployed（revision1为2026-10-09）；default namespace有account.local/hello.local/transfer.local三条kong Ingress，Gateway API HTTPRoute未安装。保留旧路由，练习使用独立Host banking-lab.local；下一步创建24_transfer-service-ingress.yaml（banking-lab namespace、class kong、strip-path false、/api/accounts与/api/transfers Prefix至transfer-service8081），Kong proxy临时port-forward28000:80避免旧Compose18000冲突，通过Host请求测试路由及后端JWT。暂不加网关JWT插件/限流，随后单独验证；manager NodePort仍保留现状，是否禁用尚待处理。

⑧用户提供kong namespace输出：controller/gateway两Pod均1/1 Running无重启；proxy ClusterIP、admin headless ClusterIP，但多个Service年龄62天（新Pod约2分钟），另有manager NodePort。不能认定全新安装或无既有路由；下一步检查Helm release list/history及现有Ingress、HTTPRoute（如API存在），确认是否复用旧release与现有配置，再配置练习入口。管理界面NodePort是否需要保留待核对，尚未验证KIC配置同步或代理请求。

⑧用户渲染确认23_kong-values.yaml生效：KIC3.5.14、Gateway3.9.5（含init容器重复）。下一步用户预览生成资源kind，再helm upgrade --install kong kong/ingress固定0.24.0、显式docker-desktop context、kong namespace/create-namespace、values文件、wait及5分钟timeout。之后helm list/status和get pods,svc；尚未安装或验证运行。路由/JWT/限流仍待后续，当前不期待请求能到业务服务。

⑧用户渲染确认0.24.0默认镜像KIC3.5/Gateway3.9。官方support页列K8s1.36推荐KIC3.5 LTS；已查官方发布KIC3.5.14及Kong OSS3.9.5。下一步手动创建23_kong-values.yaml，固定这两个patch镜像，controller/gateway各1副本及资源预算，Gateway proxy ClusterIP（后续本地port-forward），DB-less由Chart继承、Admin仅集群内供KIC管理。用helm template --kube-version1.36.1预览镜像；尚未安装，Helm4渲染已成功但运行验证待完成。

⑧Kong仓库查询：用户输出kong/ingress最高列出0.24.0，APP VERSION3.9。官方tag源码确认该Chart依赖两个kong/kong 3.2.0子Chart（controller/gateway），采用分离KIC与DB-less Gateway。0.24.0作为候选固定版本，下一步用户helm show chart与helm template提取默认容器镜像；需核对实际KIC/Gateway版本及K8s1.36兼容性，不将appVersion或成功渲染当作兼容验证，尚未安装。

⑧2026-12-11：用户明确确认昨天同event_id重投递去重测试通过；提供七个Pod均1/1 Running及Helm v4.3.0输出。消息验证待确认项已通过用户反馈收尾。下一步手动添加Kong官方Helm仓库、更新索引并查询kong/ingress Chart版本；暂不安装，待核对选定Chart、镜像及Kubernetes/Helm兼容性后固定版本、准备values并渲染。官方推荐kong/ingress用于KIC管理的DB-less Gateway，新Kong部署不直接挂载Compose的kong.yaml。

**2026-12-11 恢复练习。** 后续对话使用英语。先检查当前Pod状态及Helm是否已安装，并核对昨天同event_id重复投递测试是否实际通过；未确认前不自动重发消息。随后继续Kong/KIC Helm部署。多副本和数据库生产部署专题保持阶段⑧总结前提醒，尚不展开改造。

**2026-12-10 会话暂停，用户计划明天继续。** 三个业务服务已迁移，用户报告同步转账/权限/幂等、通知入库及消费者停机恢复验证通过。相同event_id重投递去重仅已给出指导，尚未收到明确通过反馈，明天先核对该结果，不自动重复执行重发。随后检查Helm可用性，按已批准顺序固定Kong/KIC Chart版本、准备values并渲染、安装、配置路由/JWT/限流，重新核对Keycloak签名公钥。之后完成滚动更新/回滚及Pod恢复/存储验证的待确认项、risk-service最小Helm Chart与资源归属迁移，汇总阶段⑧。总结前提醒上方多副本/数据库部署专题，再返回原遗漏项清单；不承诺明天完成全部，也未设置定时通知或停止服务。

⑧2026-12-10：用户要求先记录多副本与数据库部署专题，之后提醒讨论，已加入上方To-Do及阶段⑧总结前检查点。当前暂停专题展开，不视为授权实施改造。此前同event_id重投递验证尚未明确反馈结果，仍待确认，之后继续Kong/KIC Helm。

⑧用户报告通知缩容0→转账积压→恢复1补消费结果全部符合预期。下一步验证相同event_id重复消息：在PostgreSQL按该笔transfer_id查询Outbox id、payload、published_at；确认已发布且MySQL已有对应通知后，学习环境将该条published_at置NULL，让现有发布器重发同一payload，再核对重新发布完成及MySQL同event_id仍一条。尚未执行；不重发转账请求冒充消费者去重测试，之后进入Kong/KIC Helm准备。

⑧用户报告Rabbit队列消费与MySQL通知查询均符合预期（含转账ID对应及单条通知），本轮正常异步链路通过用户验证。下一步手动将notification-service缩容0并确认消费者0，使用新幂等键发起小额转账，观察队列Ready增加，再恢复副本1，检查积压被消费且对应transfer_id仅一条通知。此测试验证停止/恢复补消费，不等同同一event_id重复投递去重，后者仍待单独验证。

⑧用户提供notification-service rollout成功输出，确认Deployment就绪。Rabbit队列消费者数、日志及通知入库尚未反馈。下一步用户执行list_queues，进入mysql-0以notification_app连接notification_db查询notification最近记录，用之前成功转账ID对应核验；若无记录再检查Outbox与消费日志，不由Ready推断消息链路成功。

⑧用户反馈通知ConfigMap及镜像导入结果符合预期。下一步手动创建22_notification-service.yaml：ClusterIP Service8083、单副本Deployment，镜像local/Never，envFrom notification-service-config，逐项注入mysql-secret/notification-password及rabbitmq-secret/username/password；startup TCP、readiness /actuator/health，资源100m/256Mi请求、1CPU/512Mi上限。部署后检查rollout/日志及Rabbit队列consumer数；消息入库与去重另行验证，不能仅由Ready判断。

⑧通知服务继续：用户理解ConfigMap配置来源后要求继续；21号ConfigMap apply尚无明确通过反馈。下一步用户确认notification-service-config存在，并检查本地notification-service:local镜像，沿用cmd.exe二进制管道导入desktop-control-plane的containerd k8s.io，再用crictl images确认。尚未创建通知Deployment或验证消费。

⑧用户报告转账测试全部符合预期：Alice查自己200/他人404、首次转账201、同键重放200且同ID、余额仅扣一次（用户报告，未独立调用）。同步链路已通过本轮验证。开始迁移notification-service，下一步创建21_notification-service-configMap.yaml，配置local Profile、0.0.0.0:8083、MySQL/RabbitMQ集群地址，开启监听；后续复用mysql-secret与rabbitmq-secret，不另复制密码。通知消费、积压恢复及去重尚待验证。

⑧用户回复updated，按用户报告记录账户owner_sub映射已更新，未提供具体ID/UPDATE行数及Flyway历史，保留未独立核验状态。下一步通过transfer-service端口转发18081测试：新Alice Token查自己200/查Bob404；小额转账201（新幂等键）、重放200同transferId、余额仅扣一次。验证集群内Token获取及风控调用；通知服务尚未迁移，不将异步通知链路记为通过。

⑧用户查询确认新库account两账户为初始余额Alice1000/Bob500，owner_sub仍为111.../222...占位值。尚未提供Flyway历史查询结果。下一步用户从Keycloak确认Alice/Bob实际用户ID，在psql以\prompt变量输入并按固定账户ID及原占位owner_sub条件更新，核对每条UPDATE 1与查询结果；不修改V2已应用迁移文件、不重置余额。Alice历史ID已知但仍以当前Keycloak为准，Bob实际ID未提供，不编造。

⑧用户反馈移走练习表后转账服务已正常启动（用户报告，未提供新日志或Flyway历史）。下一步只读检查public.flyway_schema_history与account中的id/owner_sub，核对新库预置账户归属与导入的Alice/Bob用户ID；不假定Compose数据库手工映射已迁移。确认实际值后再指导更新归属及接口验证。

⑧Flyway阻塞已确认：用户以transfer_app查询public，仅有learning_storage_probe。此前持久化练习表与新库Flyway初始化冲突；下一步在transfer_db中创建独立learning schema，并ALTER TABLE将练习表移入，保留数据、使public为空，不开启baseline。随后退出psql/shell，在PowerShell对transfer-service执行rollout restart以立即重试，检查rollout/日志及Flyway历史。修复尚未执行或验证。

⑧转账启动根因已由日志定位：Flyway报public非空但无schema history，数据库连接已成功，并非数据库未就绪。怀疑此前持久化练习的learning_storage_probe表占用public，尚待SQL列出表确认。下一步用户以transfer_app连接transfer_db查询public表清单；不直接开启baselineOnMigrate（默认基线版本可能跳过V1），不清空数据库或删除PVC。确认仅练习表后再将其移出业务schema或清理。

⑧转账Deployment未就绪：用户rollout status返回 exceeded its progress deadline，尚无Pod状态、Events和日志，不能判断镜像、凭据、Flyway或readiness依赖中的具体原因。下一步只读采集get pods、describe pods及当前日志；有重启时再看previous日志。不延长deadline、不重启或改配置掩盖问题。

⑧20号部署指导：用户要求继续，转账镜像导入尚未明确反馈。由用户创建20_transfer-service.yaml，ClusterIP Service 8081及单副本Deployment，imagePullPolicy Never、envFrom既有ConfigMap和客户端Secret；env逐项引用postgres-secret/transfer-password、rabbitmq-secret/username/password。startup用TCP监听检查，readiness用/actuator/health（包含DB/MQ依赖），不使用依赖整体健康的liveness。apply后rollout/Pod/log验证，Flyway和owner_sub后续检查；不将就绪等同转账链路通过。

⑧用户反馈 transfer-service-config 与 transfer-service-secret 检查均正常（用户报告，助手未查询集群）。下一步先检查 Docker 中 transfer-service:local 镜像，沿用已成功的 cmd.exe 二进制管道导入 desktop-control-plane 的 containerd k8s.io，并通过 crictl images 确认；尚未执行。之后创建20_transfer-service.yaml，引用既有数据库/MQ Secret，部署后验证Flyway及账户owner_sub映射，再做同步/异步链路验证。

⑧转账配置准备：用户要求继续但未明确反馈18号Secret apply结果，保留待确认。下一步手动创建19_transfer-service-configMap.yaml，注入local profile、监听地址、PostgreSQL/MQ集群地址、外部issuer与内部JWKS/Token端点、风控Service地址；设置health show-details=never，凭据继续使用Secret。后续Deployment须通过envFrom/secretKeyRef接入；当前不代表配置已被应用读取。RISK_BASE_URL环境变量覆盖local配置中的固定localhost地址。

⑧用户报告风控健康及认证测试均符合预期：健康200、无Token401、Alice错误audience401、服务Token200；助手未独立调用。开始迁移 transfer-service，先由用户创建18_transfer-service-secret.local.yaml，仅保存 TRANSFER_CLIENT_SECRET（此前Postman已验证有效），数据库和RabbitMQ凭据后续通过既有Secret的secretKeyRef引用，不复制存储。下一步为转账ConfigMap、镜像导入及Deployment/Service；新数据库账户owner_sub映射仍须处理。

⑧风控镜像/部署验证：用户提供 crictl images 输出，节点已存在 docker.io/banking-lab/risk-service:local；rollout status 返回 successfully rolled out。二进制管道导入方案成功，先前 docker cp 文件缺失原因仍未知。下一步端口转发 risk-service 到本机18082，验证健康、无Token 401、Alice用户Token 401（aud不匹配）、有效transfer-service服务Token正常通过；JWT/角色实际接口结果仍待反馈。临时端口转发用于测试内部服务，不增加 Kong 内部路由。

⑧复制异常后续：用户输出显示显式 desktop-linux context 下节点 /tmp 为空，节点容器 ID f0d7923000ab...，未设置 DOCKER_HOST/DOCKER_CONTEXT。尚未确定 docker cp 成功但文件缺失的原因。改用 cmd.exe 二进制管道：docker image save --platform linux/amd64 直接经 docker exec -i 输入节点 ctr -n k8s.io images import --platform linux/amd64 -，跳过临时文件与 docker cp。由用户执行并检查 crictl images、Deployment rollout；尚未验证导入成功。避免 PowerShell 旧版本把二进制管道按文本处理。

⑧镜像归档复制出现异常证据：用户确认 Windows Test-Path=True，docker cp 明确报告成功复制120MB，但随后同名节点 docker exec ls 仍报文件不存在。不能继续归因于漏执行复制，导入仍未完成。下一步检查 Docker 环境变量覆盖、固定 desktop-linux context 后的节点身份及 /tmp 目录，再决定传输方案；不删除或重建节点。

⑧镜像导入未完成：用户运行 ctr import 报节点 /tmp/banking-lab-risk-service-local.tar 不存在，故尚未导入。先检查 Windows TEMP 下导出归档是否存在，再显式 docker cp 并在节点 ls 确认文件后重试；导出和复制尚无成功证据，不推断具体漏执行原因。

⑧用户启用系统容器显示后，确认 desktop-control-plane 使用 kindest/node:v1.36.1，另有 Docker Desktop kind 云提供器/镜像镜像服务。下一步手动将 risk-service:local 以 linux/amd64 导出到系统临时目录，经 docker cp 复制到节点 /tmp，再以 ctr -n k8s.io images import 导入。保留 imagePullPolicy Never，等待现有 Pod 自动重试，检查 rollout 与日志；尚未执行或验证成功。直接导入仅用于当前单节点学习环境，生产应使用镜像仓库。

⑧用户提供风控 Pod Events：成功调度 desktop-control-plane，但报 ErrImageNeverPull，Pod Pending，明确节点缺少 banking-lab/risk-service:local，应用尚未启动。下一步确认 Docker Desktop 的 Show system containers 可见性，以定位节点容器并选择本地镜像导入通道；不重建集群、不修改业务/JWT 配置，不将 Never 改为 Always 试图从未配置的公共仓库拉取。

⑧节点镜像 JSON 查询成功但无 risk-service 匹配。下一步由用户创建 17_risk-service.yaml（ClusterIP Service 与单副本 Deployment），引用 risk-service-config，镜像 banking-lab/risk-service:local，imagePullPolicy: Never 明确验证节点本地镜像可用性，startup/readiness 使用现有允许匿名访问的 /actuator/health；设置资源请求/上限，不配置 liveness。apply 后检查 Pod/事件，若 ErrImageNeverPull 再处理镜像交付，若启动成功再做端口转发及认证验证。此为待执行指导，尚未确认镜像对节点可用。

⑧风控镜像检查反馈：用户输出确认 Docker context 为 desktop-linux、Kubernetes desktop-control-plane 为 Ready，risk-service-config 已创建（5 个配置项）。本地 risk-service:local 镜像存在；docker ps 为空，不据此判断集群停止或镜像共享。节点镜像查询因 PowerShell 传递 JSONPath 引号失败，尚未取得镜像可见性结果；改用 kubectl get nodes -o json 配合 ConvertFrom-Json 查询。节点报告的镜像列表只作线索，缺失不能单独证明镜像不可用；实际容器启动仍待验证。

⑧风控部署准备：助手只读确认 16_risk-service-configMap.yaml 已存在，尚未收到 apply 验证输出。下一步由用户检查 Docker 本地 risk-service 镜像及 Docker Desktop Kubernetes 节点容器，再决定镜像交付方式；不假定 Docker 镜像自动对节点可见，不操作 kind-mof 集群。尚未创建风控 Deployment。

⑧2026-12-10：用户报告 Alice 与 transfer-service 两种新 Token 的预期声明均通过，使用既有客户端 Secret 获取服务 Token 成功。业务服务验签和 Kong 公钥仍待验证。开始迁移依赖最少的 risk-service：下一小步手动创建 16_risk-service-configMap.yaml，设置监听 0.0.0.0:8082，保留外部 issuer localhost:18080，使用集群内 keycloak:8080 的显式 jwk-set-uri 获取验签公钥，audience 仍为 risk-service。之后处理镜像可用性及 Deployment/Service；当前仅指导创建配置，不部署应用。

⑧2026-12-10：用户反馈 Keycloak 端口转发、discovery issuer、导入的客户端及 Alice/Bob 用户检查均正常（用户报告通过，助手未独立查询）。下一步在 Postman 重新获取 Alice Access Token 和 transfer-service 的 client_credentials Token，核对 issuer、sub、aud、azp 与 risk.check 角色；使用既有客户端 Secret 验证迁移后的凭据仍有效。Token 签发、业务服务验签及 Kong 签名公钥一致性尚未验证。

**2026-12-10 恢复练习。** 用户提供 kubectl get pods,pvc 输出：keycloak-0、mysql-0、postgres-0、rabbitmq-0 均为 1/1 Running；四个 PVC 均为 Bound，standard/RWO/2Gi。四个 Pod 各重启一次且时间接近，当前输出未显示持续重启，具体原因未检查。此结果确认工作负载就绪与存储绑定，不代表业务数据、RabbitMQ 策略或身份迁移已验证。下一步恢复 Keycloak 端口转发，核对 discovery issuer、Realm 和 Alice/Bob 用户 ID，再获取新的用户与服务 Token。

**2026-12-09 会话暂停，用户计划明天继续。** 当前指导停在 15_keycloak.yaml：创建 Keycloak StatefulSet/Service、导入 Realm、将本机 18080 转发到 Kubernetes，检查 issuer、客户端、角色和 Alice/Bob ID。尚未收到本步执行结果，不能记为验证通过。下次先确认这些结果及所需端口转发是否仍在运行，再用 Postman 获取新的 Alice 用户 Token 和 transfer-service 服务 Token，核对 audience/角色、客户端 Secret；随后继续业务应用迁移。助手未停止任何服务，未创建定时提醒；⑧结束后仍须返回遗漏项清单。

⑧下一步创建 15_keycloak.yaml：Headless Service keycloak:8080、单副本 StatefulSet keycloak，镜像26.8.2，start-dev --import-realm、KC_DB=dev-file、KC_HOSTNAME=http://localhost:18080；引用管理员 Secret、Realm 导入 Secret、keycloak-data PVC，Pod fsGroup=1000。startup/readiness 请求 banking-lab OIDC discovery，保证 Realm 可访问后 Ready。用户停止 Compose keycloak 后将 K8s Service 18080:8080 端口转发，检查 issuer、Realm、客户端和 Alice/Bob ID；导入/身份结果待反馈，后续仍需核对客户端 Secret 与签名公钥。

⑧Keycloak 凭据/存储准备：助手仅确认本地 keycloak-import/banking-lab-realm.json 存在，未读取敏感内容或验证导出。由用户创建 13_keycloak-secret.local.yaml（keycloak-secret，admin-username/admin-password）、14_keycloak-pvc.yaml（keycloak-data，standard/RWO/2Gi），并用 kubectl create secret generic keycloak-realm-import --from-file=banking-lab-realm.json=... 保存 Realm 导出；导出文件须小于 1MiB，否则另行设计。后续保持单实例 start-dev+持久卷的学习配置，挂载 Secret 到导入目录；并非生产数据库或高可用方案。apply/Secret 创建结果待反馈。

⑧下一步迁移 Keycloak 前先离线导出 Compose 的 banking-lab Realm：由用户先在 infra/k8s/.gitignore 排除 keycloak-import/，停止 Compose keycloak，复用其数据卷运行 export --db=dev-file --realm banking-lab --users realm_file --dir /opt/keycloak/data/export，再从原容器复制 banking-lab-realm.json 到本地排除目录，检查 Alice/Bob 用户 ID，恢复原 Keycloak。导出包含敏感凭据，不读取或提交内容；不能用管理界面部分导出替代。后续新库导入后须核对 sub、Client Secret、签名公钥，并映射预置账户 owner_sub。RabbitMQ 策略导入实际结果仍待明确反馈。

⑧下一步 12_rabbitmq-definitions.yaml：ConfigMap 保存可提交的 definitions.json（正常/DLX direct 交换机、两个 quorum 队列及绑定、精确匹配通知队列的 notification-dead-letter 策略：DLX、failed 路由、at-least-once、reject-publish）。挂载到 11_rabbitmq.yaml，等待滚动更新后由用户显式 rabbitmqctl import_definitions，再检查队列/绑定/策略。该步骤不包含密码，不自动导入；ConfigMap 更新本身不会应用 Broker 配置，空卷恢复须在用户/vhost 初始化后重新执行导入。应用正常拓扑声明与 definitions 保持一致；实际导入及消息死信效果待验证。

⑧下一步创建 11_rabbitmq.yaml：Headless Service rabbitmq（5672/15672）、单副本 StatefulSet rabbitmq（rabbitmq:4.4.1-management-alpine），固定 RABBITMQ_NODENAME=rabbit@rabbitmq-0，引用 rabbitmq-secret 并初始化 banking-lab vhost，挂载 rabbitmq-data PVC。startup 使用 check_running、readiness TCP 5672，不配置激进 liveness。手动验证 Ready/Bound、vhost/权限及通过本地 25672 端口转发访问管理界面；死信策略仍待后续恢复，尚不能认为消息链路完成。

⑧下一步 RabbitMQ 凭据与存储：用户要求继续，MySQL 部署/登录结果尚未明确反馈，不记为已验证通过。由用户创建 09_rabbitmq-secret.local.yaml（rabbitmq-secret，username/password，用户名 banking_app）和 10_rabbitmq-pvc.yaml（rabbitmq-data，standard，ReadWriteOnce，2Gi），apply 后检查 Secret 元数据及 PVC。后续 StatefulSet 需固定节点身份、创建 banking-lab vhost 并恢复死信策略；Compose 配置不自动迁移。生产凭据与策略收敛非本步完成。

⑧下一步创建 08_mysql.yaml：Headless Service mysql 和单副本 StatefulSet mysql，镜像 mysql:8.4.13，挂载 mysql-data PVC 到 /var/lib/mysql，引用 mysql-secret 的两个密码。通过 MYSQL_DATABASE/USER/PASSWORD 初始化 notification_db 与 notification_app；startup TCP 探针、readiness 使用应用凭据执行 SELECT 1。用户手动 apply 后检查 mysql-0 Ready、PVC Bound，并通过 Service 名 mysql 登录验证；文件存在不等于集群已创建，以上结果仍待反馈。

⑧转入 MySQL 凭据和存储准备：用户要求继续，未明确反馈 PostgreSQL Pod 替换及数据保留结果，仍待确认。下一步由用户创建 06_mysql-secret.local.yaml（mysql-secret，root-password、notification-password）和 07_mysql-pvc.yaml（mysql-data，standard，ReadWriteOnce，2Gi），分别 apply，describe Secret/get PVC 验证；PVC 在数据库 Pod 创建前 Pending 为预期。随后创建 MySQL Service/StatefulSet，使用官方镜像初始化 notification_db 与 notification_app。

⑧下一项手动验证 PostgreSQL 持久化与 Service DNS：在 postgres-0 内以 transfer_app 通过主机名 postgres 登录 transfer_db，创建独立 learning_storage_probe 表并插入固定记录；删除单个 postgres-0 Pod（不删除 StatefulSet/PVC），等待新 Pod Ready 后再次查询。验证数据库 Pod 重建、Service 寻址与 PVC 数据保留；尚未收到实际结果，不将数据库部署或持久化记为通过。该练习表不替代 Flyway 业务迁移。

⑧下一步由用户创建 05_postgres.yaml（Headless Service postgres 与单副本 StatefulSet postgres，镜像 postgres:16.16），引用既有 Secret、postgres-init ConfigMap 与 postgres-data PVC。POSTGRES_DB=postgres，由脚本单独创建 transfer_db；PGDATA 使用挂载卷内 pgdata 子目录，探针通过 TCP pg_isready 检查。apply 后验证 postgres-0 Ready、PVC Bound 及 transfer_app 密码登录 transfer_db。仍为待执行指导，助手未部署；仅用于单实例学习，不扩容数据库副本。

⑧文件命名约定（用户授权整理）：infra/k8s 中现有四个 YAML 按练习顺序加两位序号：01_namespace.yaml、02_postgres-secret.local.yaml、03_postgres-pvc.yaml、04_postgres-init.yaml；后续从 05_ 继续。仅重命名文件，未修改资源内容、读取密码或操作集群；同步更新本文引用。序号便于学习与查看，不代表 Kubernetes 会等待前一个资源就绪；仍逐步 apply 并验证。*.local.yaml 的忽略规则继续适用。

⑧下一步准备 PostgreSQL 初始化 ConfigMap：由用户创建 04_postgres-init.yaml，包含 01-create-transfer.sh，使用 psql 创建独立 transfer_app 登录角色及其拥有的 transfer_db，密码由后续 Pod 环境变量 TRANSFER_DB_PASSWORD 提供（来源 postgres-secret/transfer-password）。当前仅创建 ConfigMap，不执行脚本；后续挂载 /docker-entrypoint-initdb.d，首次空数据目录初始化时执行。PVC/Secret 实际状态未独立验证，数据库工作负载尚未创建。

⑧当前推进 PostgreSQL PVC：用户要求继续，但尚未提供 Secret 验证输出，不将其记为独立验证通过。由用户创建 03_postgres-pvc.yaml（banking-lab/postgres-data，standard，ReadWriteOnce，2Gi），apply 后检查 PVC 与事件；因 WaitForFirstConsumer，在数据库 Pod 创建前 Pending 为预期状态。下一步再创建初始化配置与 PostgreSQL StatefulSet/Service。

⑧用户回应 yes 并要求继续，按其反馈推进 Namespace 后续步骤，助手未查询集群验证。当前手动练习：创建 infra/k8s/.gitignore 排除 *.local.yaml，创建 02_postgres-secret.local.yaml（postgres-secret，含 postgres-password 与 transfer-password），apply 后仅 describe 验证键和值长度。数据库管理员与 transfer_app 凭据分开；Kubernetes 将使用新 PVC，不自动迁移 Compose 数据。Secret、PVC 与 PostgreSQL 工作负载尚待创建/验证。

⑧ Helm 范围已由用户确认纳入计划，按下方顺序推进。助手只读确认 infra/k8s/01_namespace.yaml 已存在，声明 banking-lab；尚未收到 apply/get 验证结果。当前下一步由用户提交该文件并确认 Namespace 为 Active，不提前跳到 Helm 安装。

### ⑧实施顺序与 Helm 学习范围（2026-12-09 用户确认）

1. 确认本地集群，创建 banking-lab Namespace。
2. 先使用原生 YAML 逐步迁移配置、Secret、持久存储和基础设施；处理 Keycloak/RabbitMQ 初始化与身份数据一致性。
3. 迁移三个业务服务，明确镜像导入/拉取方式与版本标签，配置 Service/DNS、健康探针及 requests/limits，验证内部认证和异步链路。
4. 引入 Helm：使用 Kong 官方 Chart 安装 Kong/KIC；核对兼容版本并固定 Chart 版本，保存本地 values 文件。学习 Chart、Release、values、template、upgrade --install、list/status/history 与 rollback；部署前查看渲染结果，避免输出或提交真实凭据。配置 Kubernetes 路由与插件并验证统一入口。
5. 完成滚动更新与回退、Pod 替换恢复、数据保留和整体业务验证。应用回退不等于数据库数据或迁移回退。
6. 原生 YAML 迁移验证后，为 risk-service 编写最小业务 Chart，参数仅覆盖镜像、副本、资源和认证配置；明确从原生 YAML 到 Helm 的资源管理权迁移，不让两种方式反复覆盖同一资源。验证安装/更新与生成资源。
7. 最终核对⑧完成标志，再返回既定遗漏项清单。

本阶段不将所有应用与基础设施打成总 Chart，不开发通用万能 Chart，不引入 GitOps 或复杂 Chart 依赖体系。Helm 用于部署配置与 Release 管理，不替代对 Deployment、Service、探针和存储的理解。

⑧本地集群检查已由用户输出确认：docker-desktop 的 desktop-control-plane 节点 Ready，v1.36.1，所列 kube-system Pod 均 1/1 Running；历史重启次数集中于约 48 分钟前，不能据此判定当前故障。默认 standard StorageClass 使用 rancher.io/local-path、WaitForFirstConsumer、Delete。下一步由用户创建 infra/k8s/01_namespace.yaml，声明 banking-lab Namespace，并使用显式 docker-desktop 上下文 apply/get 验证；尚未部署业务资源。

⑧环境检查反馈：用户提供 Docker Desktop 4.94.0 / Engine 29.8.2（desktop-linux）、kubectl v1.36.1，当前 Kubernetes 上下文为 docker-desktop，另有 kind-mof 上下文。无需重新创建集群或切换到 kind-mof。下一步由用户通过显式 --context docker-desktop 查看节点、kube-system Pod 和 StorageClass；集群就绪及默认存储尚待验证。

⑧开始环境核对：由用户在 Windows PowerShell 手动执行 docker version、kubectl version --client、kubectl config get-contexts，确认 Docker Desktop 与 Kubernetes 客户端/本地上下文现状。尚未创建或部署 Kubernetes 资源；根据反馈决定是否启用 Docker Desktop 内置集群，避免重复创建或重置已有集群。⑧完成后须返回下方遗漏项清单。

### 当前执行顺序（2026-12-09 用户确认，优先于下方历史建议）

先继续⑧ Kubernetes，完成现有业务的迁移与验证，再回头补齐遗漏项，用于巩固开发知识。继续由用户手动操作，助手分步指导；不提前代做业务实现。

**⑧收尾提醒：**用户确认 Kubernetes 阶段达到完成标志后，助手必须先提醒“接下来返回补齐遗漏项”，重新核对下方清单，再开始新任务；不能将 Kubernetes 部署成功当作整个学习项目全部完成。此为任务进度检查点，不是定时通知。

Kubernetes 完成后返回的清单：

1. Redis：账户基础信息缓存、TTL 60 秒、归属校验、故障回源；余额不缓存。
2. 通知查询：本人分页查询、JWT/audience、Kong 路由及越权验证。
3. 转账详情：仅转出方可查询，补相应授权验证。
4. 配置可复现性：Keycloak/RabbitMQ 初始化或导出、Maven Wrapper、操作与请求示例；核对 Kubernetes 阶段已补内容，避免重复。
5. 授权和故障验证：调用方身份约束、读取超时、并发/回滚、MQ 停机补发、令牌边界等尚未确认项。
6. 对齐设计差异：通知接收方、错误体、幂等键字符集、Keycloak 存储选择；先明确取舍，不机械回退到草案。

为完成 Kubernetes 迁移所必需的配置初始化、Secret、持久存储和健康检查，仍在⑧内完成，不因上述延期而跳过。

### 2026-12-08 原始设计覆盖核对

对照原始设计与当前源码，只读检查发现以下缺口；本次未修改业务代码、运行服务或测试，也未擅自改变执行顺序。

- 已遗漏的功能：账户基础信息 Redis 缓存（TTL 60 秒、数据库归属校验、故障回源，余额不缓存）；GET /api/transfers/{id} 的本人转出记录查询；GET /api/notifications 的本人分页通知查询及 JWT 认证、通知 audience、Kong 路由配套。通知消费入库已完成，不等于查询闭环已完成。
- 实施可复现性待补：当前未见 Maven Wrapper、统一启动/请求示例，以及 Keycloak Realm、RabbitMQ 死信配置的导出或初始化文件；Compose 现有卷能保留手工配置，不等于空卷环境能从仓库完整恢复。Keycloak 仍为 start-dev 且使用自身数据卷，未按原设计接入独立 PostgreSQL keycloak_db。
- 授权细节待核对：risk-service 当前校验 JWT 与 risk.check 角色，但未见显式调用客户端身份（如 azp）的限制；原设计要求服务身份与权限均匹配。不要将仅角色检查描述为显式锁定 transfer-service 调用方。
- 验证待补：风控读取超时、并发同键/不同转账、入账失败回滚、RabbitMQ 停机后的 Outbox 恢复、JWT 过期/错误 issuer 等尚无逐项明确通过记录；新增缓存/查询接口还需对应降级与越权验证。
- 设计与实现差异待对齐：原设计通知给转出方，当前 recipientSub 使用收款账户 ownerSub；错误体采用 Problem Details，未统一原设计 code/message/requestId；幂等键未限制原设计 ASCII 字符集。需明确保留当前选择还是调整，不应全部机械视作缺陷。AUTO 确认配合事务提交顺序、5 秒扫描等已有实现选择也不应自动回退到原草案。
- ⑧ Kubernetes 属于后续计划而非遗漏。此前建议先补业务再迁移；2026-12-09 用户已明确选择先 Kubernetes，再补缺口，以上方当前执行顺序为准。

### 阶段复习资料与历史进度

第二阶段复习资料：[转账功能回顾](practise%20recap/stage_02_transfer_function_review.md)，包含转账流程图、表约束、账户锁、幂等 SQL 与参数比对、HTTP 状态、关键配置及验证记录；区分②逻辑与后续风控、Outbox、JWT 扩展。

第三阶段复习资料：[同步风控调用回顾](practise%20recap/stage_03_synchronous_risk_call_review.md)，包含调用时序图、请求与规则代码、RestClient 超时及错误映射、事务边界、配置和验证记录；区分③原始逻辑与⑤后续认证扩展。

第四阶段复习资料：[异步通知回顾](practise%20recap/stage_04_async_notification_review.md)，仅覆盖 Stage ④：架构图、实施步骤、Outbox 与消费端关键代码、重试与死信配置、验证结果及排错要点。

第七阶段复习资料：[容器化联调回顾](practise%20recap/stage_07_containerization_integration_review.md)，包含逐步实施过程、Dockerfile 与构建配置、容器网络和 JWT 地址、认证时序图、异步通知及整体架构图、验证结果和修改后的操作方式。

**⑦容器化联调已完成（用户报告）。** 用户在最终确认中报告移除 18081/18082 临时映射后的网关链路，以及整套 Compose 停止再启动后的数据与功能恢复均符合预期。结合此前三个应用镜像、服务间认证调用、转账幂等、异步通知入库和 Kong 容器上游验证，达到⑦完成标志。助手未执行启动或测试，未独立复验。下一阶段为⑧ Kubernetes；先核对 Docker Desktop 本地 Kubernetes 的可用性、kubectl 上下文和节点状态，再逐步迁移配置与工作负载，尚未执行⑧操作。

⑦用户报告 Kong 上游迁移及经 18000 的完整验证均已完成，包括认证、转账与重放、余额只扣一次和通知入库；以上为用户报告，助手未执行联调。下一步手动移除 transfer-service 的 18081:8081 和 risk-service 的 18082:8082 临时 ports 映射，重建相关容器并重启 Kong，验证直接访问端口关闭、网关账户查询及全新转账仍成功。随后再验证整套 Compose 停止/启动，不删除持久卷；⑦最终收尾尚待完成。

⑦用户报告通知容器及上一组异步通知验证正常，助手未执行联调；只读确认 Compose 已包含三个应用服务。下一步由用户将 Kong 上游从 host.docker.internal:8081 改为 transfer-service:8081，解析配置并重启 Kong，经 18000 验证认证、转账重放及通知入库。网关迁移尚待验证，18081/18082 临时宿主机映射暂时保留，后续收口。

⑦下一步接入 notification-service 容器：助手只读确认 Dockerfile 仍将 JAR 复制为 app.tar，监听器要求 local Profile，数据库及 RabbitMQ 默认指向 localhost。由用户修正文件名并重建镜像，Compose 设置 mysql:3306、rabbitmq、local Profile，数据库密码复用 MYSQL_PASSWORD 映射到 NOTIFICATION_DB_PASSWORD；停止 Windows 通知实例，启动容器并通过全新转账及 MySQL 通知记录验证。用户尚未明确反馈上一组容器转账验证，仍待确认。

⑦下一项验证：通过 localhost:18081 使用 Alice Token 发起 1.00 CNY 转账，验证转账容器自动向 Keycloak 获取服务 Token 并直连风控容器；原样重放应返回 200、transferId 相同且余额仅扣一次。用户仅要求继续，尚未明确报告转账容器健康检查及账户查询结果，本次不记为通过。通知容器和 Kong 上游迁移仍未完成。

⑦用户报告改用 transfer-service 的 client_credentials Token 调用风控容器成功；助手未执行验证。Alice Token 的 audience 不含 risk-service，不适用于此接口。下一步由用户修正 transfer-service Dockerfile 仍存在的 app.tar 目标名并重建镜像，在 Compose 接入 PostgreSQL、RabbitMQ、Keycloak 和 risk-service，临时映射 18081 验证转账容器。Kong 上游尚未迁移，端到端转账仍待验证。

⑦风控容器启动受阻：用户报告 Unable to access jarfile /app/app.jar；助手只读检查发现 risk-service Dockerfile 的 COPY 目标为 app.tar，而 ENTRYPOINT 读取 /app/app.jar。下一步由用户手动修正为 app.jar、重新构建风控镜像并重建容器，启动及 JWT 验证仍待确认。

⑦用户已提供三个 banking-lab 应用镜像的列表，镜像构建成功由用户报告。下一步手动固定 Keycloak KC_HOSTNAME=http://localhost:18080，启动 risk-service 容器，覆盖 SERVER_ADDRESS=0.0.0.0、使用 keycloak:8080 的 jwk-set-uri 并保留 localhost:18080 issuer 校验；临时映射 18082 便于 Postman 验证。镜像构建成功不代表容器启动或 JWT 联调通过，当前均待验证。

⑦打包：用户报告 mvn -DskipTests package 为 BUILD SUCCESS；助手只读确认三个 target 目录的 JAR 存在，未执行构建或测试。下一步由用户为三个服务各创建相同的运行时 Dockerfile（Java 17 JRE、非 root 用户、复制本地已打包 JAR）和 .dockerignore，以服务目录为构建上下文分别构建 banking-lab/*:local 镜像；暂不运行应用容器，容器网络和认证地址后续配置。

当前进入⑦容器化联调。先由用户在根目录执行 mvn -DskipTests package，生成三个 Spring Boot 可执行 JAR；随后创建 Dockerfile、构建镜像，再配置完整 Compose 及容器网络地址，重点区分 Keycloak issuer 与容器内访问地址。此打包步骤不运行集成测试，不代表测试通过；助手未执行构建、修改业务代码或启动服务。打包结果待用户反馈。

第六阶段复习资料：[Kong 网关接入流程回顾](practise%20recap/stage_06_kong_gateway_adoption_review.md)。按用户要求原样保存聊天总结，包含逐步配置说明、验证结果、JWT 流程图、完整调用时序图和职责边界。

⑥核心闭环已由用户明确报告通过：启用 Kong JWT 和限流后，最终转账首次 201、原样重放 200 且 transferId 相同、余额仅减少 1.00。结合此前路由健康检查、独立 JWT 拦截对照和限流 429/恢复验证，完成⑥主要练习。以上为用户报告，助手未执行联调。按用户要求先总结⑥接入步骤及架构，再进入⑦，暂不执行容器化操作。当前限制包括：本机仍可直连 8081、标准 JWT 插件公钥手动维护及不检查 audience、限流为单节点/IP 维度；后端继续负责完整 JWT 和业务授权。

⑥限流：用户报告 IP/local 每分钟 5 次限流验证正常（超限 429、窗口恢复），助手未执行联调。当前收尾步骤：将演示阈值提高为每分钟 60 次并重新加载 Kong，再使用 Alice JWT、全新幂等键经网关发起转账和重放，确认启用 JWT 与限流后的完整链路 201/200、余额只扣一次。此前网关转账步骤未明确单独反馈，本次仍待用户验证；完成后进入⑦应用容器化。

⑥最新验证：用户明确报告网关独立认证对照符合预期：transfer-service 停止时，无令牌/非法令牌为 401，有效用户令牌因上游不可达返回 502/503；恢复后有效请求为 200。助手未执行验证。下一步在 transfer-api 添加 rate-limiting 插件，以 IP 为维度、local 策略、每分钟 5 次，使用只读账户请求验证 429 与下一分钟恢复；同一路由下接口共享配额，当前是单 Kong 节点限流，不是按 JWT sub 的用户限流。

⑥当前：只读确认 kong.yaml 已添加 RS256 credential 和 transfer-api 的 JWT 插件，用户未明确提供 parse 或认证响应结果，仍待运行验证。下一步暂时停止 Windows transfer-service，保持 Kong 与 Keycloak 运行：无令牌/非法令牌访问网关应为 401，有效 Alice 令牌应通过网关认证后因上游停机得到 502/503；再恢复 transfer-service，验证有效令牌返回 200。该对照用于证明认证拦截发生在网关，不修改业务数据。

⑥最新：用户报告已保存 Keycloak 公钥，助手只读确认 PEM 文件存在（未验证密钥匹配或内容有效性）。当前手动步骤为在 Kong 声明文件顶层添加 banking-lab-issuer Consumer、RS256 JWT credential（key 为完整 Realm issuer，rsa_public_key 内嵌 PEM），在 transfer-api 路由启用 jwt 插件，验证 exp、仅从 Authorization 读取令牌。随后 parse 校验并重启 Kong；接口及网关拦截效果尚待验证。公钥文件不会被 Kong 自动引用，需将内容复制到声明配置。

⑥下一步开始 Kong 标准 JWT 插件配置，先由用户在 Keycloak banking-lab Realm settings → Keys 核对签名算法 RS256 并取得当前签名公钥，保存到 infra/kong/keycloak-public-key.pem。此前经 Kong 转账及重放已给出步骤，用户要求继续但未明确逐项结果，仍保留待确认。随后以 Realm 为信任来源配置 Kong Consumer/JWT credential，插件只挂 transfer-api 路由；保留后端 audience 和业务授权检查。公钥手动配置不具备自动 JWKS 密钥轮换能力。

⑥当前步骤：已指导经 Kong 查询账户的无令牌 401、本人 200 和他人 404；用户要求继续，未明确提供逐项结果，暂不记为全部验证通过。下一步经 localhost:18000/api/transfers 使用 Alice JWT 和全新 Idempotency-Key，验证首次 201、原样重放 200、transferId 一致及余额只扣一次。风控保持内部直连，Kong 尚未启用认证插件和限流。

⑥最新反馈：用户报告 Kong 启动及通过 localhost:18000/actuator/health 代理到 transfer-service 的健康检查正常；以上为用户报告，助手未执行验证。下一步通过 Kong 访问账户接口：无令牌 401，Alice 有效令牌查询本人账户 200、查询 Bob 账户 404。此时 Kong 尚未配置 JWT 插件，401 和账户归属授权来自 transfer-service，不能描述为网关已验签。

2026-12-08 用户明确要求进入下一阶段，现开始⑥。第一步手动添加 Kong DB-less 声明式配置及 Compose 服务，代理到 Windows 上的 transfer-service（host.docker.internal:8081），仅暴露本机代理端口 18000，健康检查路由用于验证网络；微服务 JWT 校验保留，尚不启用网关 JWT 插件和限流。助手仅提供步骤及维护文档，不启动容器或修改业务代码。网关启动及路由尚待用户验证。

第五阶段复习资料：[安全认证与授权开发流程回顾](practise%20recap/stage_05_authentication_authorization_development_review.md)，包含代码开发步骤、Keycloak 与 Spring 职责、用户和服务 JWT 调用图、principal 与 provider 配置引用、异常处理和验证清单。当前按用户要求回顾⑤，尚未执行⑥部署步骤。

**最新阶段汇总：⑤核心用户与服务认证链路已由用户报告通过，下一主题进入⑥ Kong 网关入口。** 用户报告错误服务凭据并重启后转账返回 503 且余额不变，恢复真实凭据后相同请求首次 201、重放 200，余额只减少一次；结合此前用户身份转账授权、风控缺角色 403 及恢复 200，完成⑤主要学习闭环。助手未执行联调；历史未明确报告的单项验证仍保持待确认。⑥先采用 Kong DB-less 路由代理，保留微服务 JWT 验证；限流及网关认证随后逐步加入。标准 JWT 插件不能当作自动发现 Keycloak JWKS 的完整 OIDC 集成，需核对版本与插件能力后再决定网关校验方式；内部风控调用保持直连。

以下完成情况依据用户在本聊天中的验证反馈，不代表助手重新执行了全部检查。

**当前阶段汇总（优先于下方历史过程记录）：④主要完成标志已由用户报告通过，开始⑤身份认证。** 用户确认 MySQL 恢复后重放正常死信事件，通知由零条变为一条，再次重放仍为一条；结合已通过的停机补消费和非法事件死信验证，完成④核心闭环。未独立核对精确重试次数、重试期间数据库恢复，以及历史提及的事务末尾回滚测试。保留原死信作为学习记录，复制重放不代表已清理死信。⑤第一步手动在 Compose 添加并启动 Keycloak，验证管理控制台登录；后续创建 realm、用户、客户端，接入用户 JWT 和服务令牌。Keycloak 本步采用带持久卷的开发模式，不代表生产部署。

- ① 已完成：基础设施启动、数据库连接和 MQ 基础操作已验证。
- ② 进行中：transfer-service、Flyway 迁移、预置账户、账户查询接口及转账 Service 已实现。
- 转账 Service 集成测试已报告通过：成功转账、重复请求不重复扣款、余额不足拒绝、余额不足时转账记录回滚、同一幂等键参数改变返回 409、不能从他人账户转账。
- HTTP 转账接口已创建并通过用户手动验证：首次转账返回 201，原样重放返回 200，转账 ID 相同，余额只变化一次；同一幂等键改变金额返回 409，余额不变。
- 为 HTTP 状态码区分新增 `TransferResult(response, created)`；首次创建与重放返回不同标记，用户已报告调整后的 6 个 Service 集成测试全部通过。当前使用仅在 `local` Profile 启用的固定 Alice 身份入口。
- 用户明确选择跳过本轮 HTTP 金额为零返回 400、余额不足返回 422 及余额不变的手动验证；这些场景不能记为 HTTP 验证通过。已有 Service 层测试结果保持不变。
- 按用户指示进入③；②的上述 HTTP 手动验证保留为未验证项。
- 尚未独立验证扣款后入账失败时的整体回滚，也未验证并发转账；不得将现有测试描述为已覆盖这些场景。
- ③核心练习已完成：risk-service、金额上限接口、RiskClient 和 TransactionTemplate 已接入；用户报告已有测试通过，真实 HTTP 联调确认超限返回 422、停机返回 503、余额不变，收款账户黑名单规则也已验证。读取超时尚未独立验证，不能将停机验证当作读取超时验证。
- ④进行中：Outbox 入库、RabbitMQ 拓扑和定时发布器已由用户验证；新增事务末尾失败回滚测试的结果尚未明确确认。用户确认 notification-service（8083）启动、MySQL V1 通知表迁移和健康检查正常，并反馈通知幂等入库、事务服务及 RabbitMQ 连接配置均正常。助手只读检查确认 RabbitMQ 配置实际位于 application.yaml，消费者 auto-startup 仍为 false；未重新运行测试。下一步先配置死信交换机、死信队列和策略，再实现监听、校验与有限重试，最后开启消费。⑤～⑧尚未完成。
- 曾提前给出 Keycloak 启动指导，但用户未确认完成；已决定回到原顺序，不把⑤记为已开始或完成。
- 用户报告已完成通知死信交换机、Quorum 死信队列、绑定及业务队列死信策略配置；助手未连接 RabbitMQ 复核。当前继续实现事件校验和监听器，保持消费者关闭；有限重试配置及实际消费验证尚未完成。
- 助手只读确认监听器源码及有限重试配置已添加（max-retries: 2，default-requeue-rejected: false），auto-startup 仍为 false；未执行编译或启动。当前下一步由用户开启消费者并核对真实转账事件入库，正常消费、重复投递及死信行为尚待验证。
- 最新反馈：用户在消费者启用排查后报告一切正常；未提供具体队列指标、Profile 日志或 MySQL 查询结果，正常消费的具体证据仍待补充。已指导手动重放同一已发布事件两次并核对事件 ID 记录为一条，用户要求继续但未明确反馈计数结果，因此不记为已通过。当前下一步验证通知服务停机后重启补消费；有限重试和死信转移仍待验证。
- 用户明确报告停机后补消费按预期通过：按上一步操作，通知服务停止期间转账成功，消息积压；服务重启后对应通知由零条变为一条。此为用户报告结果，助手未执行联调。下一步验证非法事件不入库并进入死信队列；本次死信验证不等同于数据库瞬时故障恢复或精确重试次数验证。
- 死信验证尚未通过：用户发布非法事件后看到应用异常，但死信队列未增加、业务队列 Total 为 1。当前暂停推进，先收集业务队列 Ready/Unacked/Consumers、实际生效策略、死信绑定和应用异常，定位消息状态；不得据此直接断定监听失败或死信策略错误。
- 上述死信阻塞已由用户修复并明确报告按预期通过：非法事件进入死信队列且不入库。用户未说明具体修改，不能将根因断言为缺少绑定。下一步查看死信消息 x-death 信息；数据库瞬时故障恢复、精确重试次数与重复事件计数仍未明确确认。
- 数据库故障练习：用户明确报告 MySQL 停机测试后死信队列消息数增加一条；尚未确认实际尝试次数或瞬时故障恢复。下一步恢复 MySQL，按本次 transferId 定位正常死信事件，复制原始正文重放并核对通知由零条变为一条，再次重放仍为一条；保留原死信供学习，不将复制重放描述为自动移除死信。

## ② HTTP 转账接口检查清单

1. 创建 `POST /api/transfers`，仅在本地学习阶段使用预置 Alice 的固定测试身份。
2. 启用请求参数校验，校验 `Idempotency-Key`。
3. 明确新建成功与幂等重放的 HTTP 响应：新建 201，重放 200。
4. 用 PowerShell 验证成功转账、重复请求、余额不足、幂等键冲突和参数错误。
5. 对照②完成标志核对剩余问题，再进入③风控微服务与同步调用。

固定测试身份不能从请求正文或任意客户端用户头中获取，不代表已经实现认证。到⑤时替换为经过验证的 JWT `sub`，同时完成用户身份与账户归属的关联。

## ③同步服务调用检查清单

1. 手动创建 risk-service Maven 子模块，配置 8082 端口并启动。
2. 提供内部风控检查接口，先实现单笔金额上限规则，再补简单黑名单规则。
3. transfer-service 使用 RestClient 调用风控，配置连接与读取超时；外部调用不持有账户行锁。
4. 风控拒绝或不可用时，不提交转账与余额修改；超时等依赖故障映射为 503。
5. 服务 JWT 认证留到⑤；当前内部接口只用于本地练习。

## ④异步通知检查清单

1. 创建 PostgreSQL Outbox 表。
2. 转账成功时，在同一数据库事务中写入一条事件；幂等重放不重复写入。
3. 配置 RabbitMQ 持久化交换机、队列和绑定；实现 Outbox 发布，确认 broker 接收且成功路由后再标记已发布。
4. 创建 notification-service，消费事件并在 MySQL 中保存通知；以事件 ID 唯一约束实现幂等，数据库提交后再确认消息。
5. 验证通知服务停机后重启可补消费，以及消息重复投递不重复生成通知。

Outbox 发布采用至少一次投递：发布成功但数据库标记失败时可能重发，不能宣称端到端恰好一次。

## 下一步：⑤身份认证

当前反馈：用户确认 Keycloak 管理控制台已打开，已指导登录并创建 banking-lab Realm、Alice/Bob 用户及密码，用户要求继续但未提供用户 ID 或登录验证结果。当前下一步创建公开学习客户端 banking-lab-cli：Authorization Code + PKCE S256，精确回调 http://127.0.0.1:18090/callback，关闭密码授权和隐式流程。下一步再手动获取用户令牌并核对身份；不提前修改账户归属或宣称 JWT 接入完成。

1. 手动添加 Keycloak Compose 服务和持久卷，启动并登录管理控制台。
   - PKCE 配置位置更正：26.8.2 官方文档列在客户端 Settings → Capability config → PKCE method，选择 S256。此前建议到 Advanced 查找不准确；用户已明确确认设置完成。当前练习通过 PowerShell 生成 verifier/challenge/state，浏览器登录后手动复制回调 URL 换取令牌，不运行回调 HTTP 服务；Access Token 获取和身份核对结果尚待用户反馈。
2. 创建 banking-lab realm、Alice/Bob 用户及学习客户端；用户登录采用 Authorization Code + PKCE，服务调用采用 Client Credentials。
   - 已指导手动获取 Access Token 和调用 UserInfo，用户未明确确认返回值，保留待确认。当前配置 banking-lab-cli 专属作用域中的 Audience mapper（Included Custom Audience: transfer-service；加入 Access Token，不加入 ID Token），重新登录后核对 aud；JWT 解码不等于验签。
3. transfer-service 校验用户 JWT（签名、issuer、时效、audience），用 sub 替换固定 Alice 身份，并关联账户 owner_sub。
   - 用户在 Postman OAuth 2.0 获取令牌指导后反馈 all work；明确记录为令牌获取流程已由用户报告正常，尚未逐项确认账户查询状态码。只读复核发现 TransferController 仍声明 Idemotency-Key（拼写错误），保留 local Profile 和未使用的固定身份常量；实际调用已使用 jwt.getSubject()。下一步手动修正请求头、清理旧固定身份入口标记，然后用 Alice 令牌验证正常转账、幂等重放和不能从 Bob 账户扣款。
   - 最新反馈：用户报告账户详情与余额查询增加归属条件后编译通过；助手未执行编译或 HTTP 验证。下一步在 Keycloak 核对 Alice/Bob 用户 ID，手动关联本地预置账户 owner_sub，再获取新令牌进行认证授权联调。仅调整两个练习账户，不修改历史 Flyway 迁移、转账记录或已产生的事件。
   - 用户报告 SecurityFilterChain 和转账控制器修改后的编译通过，尚未执行 HTTP 认证授权联调。当前指导为账户详情和余额查询增加 owner_sub SQL 条件，控制器从已认证 Jwt 传入 subject；查询不到（不存在或不属于本人）统一 404。先编译，再在下一步核对 Alice/Bob 实际 ID 并关联本地账户；不改历史 Flyway 迁移、转账幂等记录或旧事件身份。
   - 2026-12-07 用户确认资源服务器依赖和 JWT 配置添加后编译通过。当前指导创建无状态 SecurityFilterChain，并将 TransferController 固定身份替换为 @AuthenticationPrincipal Jwt.getSubject()、修正 Idempotency-Key；本步只编译，账户归属关联和查询授权完成后再启动 HTTP 联调。助手未修改业务代码或运行编译。
   - Audience 阻塞已解除：控制台预览含 transfer-service 和 account，用户重新获取实际令牌后明确报告通过。此前提供 sub 为 07dfa160-f341-4d62-8375-a2cda263c8d7，仍需与 Alice 用户核对；JWT 解码不代表资源服务已验签。当前下一步手动添加 Boot 4.2 的 spring-boot-starter-security-oauth2-resource-server 依赖及 issuer-uri/audiences 配置，先编译；后续添加 SecurityFilterChain 并移除控制器固定身份，再启动联调。只读检查另发现请求头拼写 Idemotency-Key，后续统一修正为 Idempotency-Key；账户查询还缺归属校验，不能仅靠 authenticated 宣称授权完成。
4. risk-service 校验服务令牌和所需权限；transfer-service 获取服务令牌调用风控，内部调用不经过外部 Kong。
   - 用户明确报告完整链路按预期通过：Alice 请求首次转账 201、相同请求重放 200 且 transferId 相同，余额仅减少 1.00；以上为用户报告，助手未执行联调。下一步临时将 transfer-service 进程环境变量 TRANSFER_CLIENT_SECRET 设置为错误值并重启，清除内存服务令牌，以全新幂等键验证返回 503、数据库余额与记录不变；随后恢复真实 Secret、重启并以同一失败请求重试，确认可正常成功且只扣款一次。不修改 Keycloak 中真实 Secret。
   - 只读确认 RiskClient 已获取服务令牌并设置 Bearer 请求头，TransferController 已使用正确的 Idempotency-Key；发现 catch 仍只捕获 RestClientException，OAuth2AuthorizationException 虽已导入但未捕获。当前指导先补齐异常映射，再手动编译、重启 transfer-service，以 Alice 用户令牌执行新幂等键的正常转账及重放，核对余额只扣一次；此完整服务身份链路尚未报告验证通过。
   - 用户报告 OAuth2ClientConfig 弃用问题已修正，未明确提供编译输出，暂不独立宣称编译通过。当前手动接入 RiskClient：注入 OAuth2AuthorizedClientManager，以 risk-client 注册和固定 transfer-service principal 获取可复用的服务令牌，设置 Bearer 请求头；OAuth2 获取失败及 HTTP 调用失败统一映射 503，原有风控拒绝 422 和超时保持不变。完成后先编译，再验证真实转账链路。
   - 当前阻塞：用户截图显示 OAuth2ClientConfig 的 messageConverters(Consumer) 和 defaultStatusHandler(ResponseErrorHandler) 弃用提示，尚非编译失败证据。已核对新版 API，指导改为 configureMessageConverters（禁用默认转换器并添加表单及 OAuth2 响应转换器）与双参数 defaultStatusHandler，复用 OAuth2ErrorResponseErrorHandler.handleError；待用户修改并编译确认。
   - 只读确认 transfer-service 已添加 risk-client 注册配置；用户要求继续，但未明确报告上轮编译结果。当前手动创建 OAuth2ClientConfig：显式 Client Credentials provider、服务级 AuthorizedClientServiceOAuth2AuthorizedClientManager、令牌端点连接 1 秒/读取 2 秒超时；先编译，后续再注入 RiskClient 并将令牌获取错误映射为 503。现有配置与源码的存在不等同于运行验证通过。
   - 用户明确报告缺少 risk.check 返回 403、恢复角色并重新获取令牌返回 200 的验证正常；此为用户报告，助手未执行联调。下一步给 transfer-service 添加 Spring OAuth2 Client 依赖与 Client Credentials 注册配置，Client Secret 通过 TRANSFER_CLIENT_SECRET 环境变量提供，先编译；随后使用面向服务调用的 AuthorizedClientServiceOAuth2AuthorizedClientManager 获取和复用服务令牌，并接入 RiskClient，保留现有 HTTP 超时和失败不扣款行为。
   - 已指导重启 risk-service 并通过 Postman 验证无令牌 401、合法服务令牌 200、Alice 令牌因 audience 不符而 401；用户要求继续，尚未明确逐项报告结果，以上暂记为待确认。当前下一步暂时移除 transfer-service 服务账户的 risk.check 角色，保留显式 risk-service audience mapper，重新获取令牌验证 403，然后恢复角色并重新获取令牌确认 200；旧令牌中的角色不会因移除分配而自动改变。
   - 用户报告 risk-service 资源服务器依赖与 issuer-uri/audiences 配置编译通过；助手未运行编译。当前下一步手动新增 SecurityConfig，提取 resource_access.risk-service.roles 中的 risk.check 为 GrantedAuthority，仅允许具备该权限的 POST /internal/risk/check，放行健康检查并拒绝其他入口；本步先编译，接口认证及调用方携带令牌仍待联调。
   - 用户已提供 Client Credentials 响应，令牌 payload 包含 aud=[risk-service, account]、azp=transfer-service 和 resource_access.risk-service.roles=[risk.check]；已核对声明内容，尚未验签或验证接口授权。当前手动步骤为给 risk-service 添加资源服务器依赖、issuer-uri 与 audiences 配置，先编译；随后添加角色映射和 SecurityFilterChain，再联调 401/403/200。服务调用方尚未自动获取令牌，暂不重启启用新认证配置的风控服务。
   - 已指导创建 transfer-service 机密客户端并通过 Postman Client Credentials 获取令牌；用户要求继续，未明确提供本步响应结果，暂不记为验证通过。当前指导创建 risk-service 客户端及 risk.check 客户端角色，赋给 transfer-service 服务账户，在其 dedicated scope 配置 risk-service Audience；重新获取令牌核对 aud 和 resource_access.risk-service.roles。尚未启用风控接口认证。
   - 用户报告本轮转账授权验证全部正常：Alice 正常转账首次 201、相同请求重放 200 且只扣款一次；Alice 尝试从 Bob 账户扣款返回 403，余额不变。以上为用户报告，助手未执行联调。下一步在 Keycloak 创建 risk-service 资源客户端和 transfer-service 机密客户端，采用 Client Credentials，并配置服务令牌的目标 audience 与风控调用权限；本步不提前启用 risk-service JWT 校验，避免中断尚未接入服务令牌的调用。
5. 验证无令牌和错误令牌被拒绝、用户不能操作他人账户、无合法服务令牌不能调用风控。

## 架构边界

- transfer-service 拥有账户、余额、转账记录和 Outbox，使用 PostgreSQL。
- risk-service 提供内部同步风控接口；初期采用简单的单笔金额上限和黑名单规则。
- notification-service 消费 RabbitMQ 消息并将通知存入 MySQL。
- Redis 后续用于账户基础信息缓存；余额扣减以数据库事务和账户锁为准。
- Keycloak 负责签发用户及服务令牌；微服务执行对应的身份与权限验证。
- Kong 作为外部入口；内部风控调用和 MQ 通信不绕回外部 Kong。
- 当前开发方式为 Windows 上运行 Java/Maven，Docker Desktop 运行基础设施；后续再容器化应用并迁移到本地 Kubernetes。
- 这是学习项目，不将其描述为具备完整银行账务、清算或生产高可用能力的系统。



