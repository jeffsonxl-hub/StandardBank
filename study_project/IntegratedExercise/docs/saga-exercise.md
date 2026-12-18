# Fixed-term deposit Saga exercise

## Agreed scope

On 2026-12-15 the user chose to begin this exercise before resuming PostgreSQL TLS. The user writes code, runs checks and starts services; the assistant gives one small step at a time and reviews evidence. The user reported skeleton compilation, database login and application database health complete; the assistant has not independently executed those checks. Saga behavior remains unverified.

Goal: open a fixed-term deposit across two services without losing funds or processing a debit twice.

- Existing transfer-service owns account balances, funds reservations and debit records.
- New deposit-service owns deposit contracts and durable Saga progress, using a separate PostgreSQL database and database credentials. Sharing the PostgreSQL server is acceptable; cross-database writes are not.
- Deposit-service coordinates reserve funds → create pending contract → capture funds → activate deposit.
- RabbitMQ and transactional Outbox carry commands and outcomes. Local state changes and outgoing messages commit together. Consumers record message processing with business changes in their local transaction.
- Orchestration was selected for a visible, easy-to-follow workflow. Choreography spreads decisions between event handlers; a Saga framework adds unnecessary setup for this exercise.
- Start with local Java processes and existing Docker infrastructure. Kubernetes deployment is outside this exercise.

## Business rules

- Use one existing supported currency, positive amounts with the project's existing precision, and an authenticated account owner. Derive identity from JWT rather than trusting an owner supplied in the request body.
- Available balance = posted balance minus active reservations. Ordinary transfers must respect reservations under the same account lock used by reservation operations.
- Reservation lifecycle: RESERVED → CAPTURED or RESERVED → RELEASED. A released reservation cannot be captured; a captured reservation cannot be released. Repeated commands return the recorded result without repeating money movement.
- Use a stable Saga ID and command IDs, with request idempotency scoped to the authenticated user. Reject reuse with a different request.
- Before capture, a definitive business rejection triggers cancellation and release; keep retrying compensation until confirmed. Do not report a failed Saga as fully compensated while money is still reserved.
- A timeout is an unknown outcome, not a business rejection. Retry the same logical command or query its recorded result.
- After confirmed capture, recover forward by activating the deposit. Activation after funding is a local, retryable transition without fresh product eligibility checks. Persistent errors remain visible for investigation.
- Persist Saga state and outgoing next-step commands atomically. Recover pending work after restart. Ignore duplicate or obsolete outcomes using state guards; do not start independent automatic reservation expiry in this exercise.
- Deposit activation represents the simplified deposit liability in this learning model; this is not a full double-entry ledger or production banking product.

## Active guidance order (user change, 2026-12-16)

This order overrides next-step instructions in older checkpoint notes. Keep existing code; the user performs implementation manually, one small step at a time.

1. Normal-path state meanings, transition triggers and next actions (user reported understanding; implementation not verified).
2. Compensation rules and confirmation of release (guidance provided; implementation not verified).
3. Timeout and restart recovery, including unknown outcomes (guidance provided; implementation not verified).
4. Terminal-state rules, duplicate results and obsolete results (guidance provided; implementation not verified).
5. Map existing code to the completed rules and identify gaps without rewriting working components (source mapping complete; runtime behavior not verified).
6. Implement the missing coordination logic by following one deposit through the services (published-command retry is implemented and the user reports the local reserve scenario passed).

Read-only inspection on 2026-12-16 confirms the Outbox V2 migration file exists. The user replied "ready now" to the migration-confirmation step; record this as user-reported readiness without raw query results or independent database verification. Rule-first guidance and existing-code mapping are covered. No migration, service or test was executed by the assistant.

### End-of-day checkpoint: 2026-12-16

The user reported publication checks worked as expected and explicitly stopped for today, intending to resume tomorrow. Record log/Ready-message/published_at/Saga-state checks as user-reported only; no raw evidence or independent runtime verification was supplied. Saga remains RESERVING_FUNDS. Earlier successful request/replay checks and the rollback test are also user-reported. The complete Saga is not implemented or verified.

Resume with transfer-service's ReserveFunds command-ID deduplication and durable outcome storage. First inspect existing transfer Outbox constraints and guide one minimal storage step; enable consumption/result delivery only after those safeguards are ready. Do not repeat publication setup or consume queued commands without deduplication. Later work still includes local contracts, guarded Saga transitions, compensation, timeout recovery and terminal verification. Keep manual operation and one small step per response. No service start/stop, implementation or scheduled reminder is performed as part of this pause; deferred funds validation and PostgreSQL TLS remain deferred.

### Active implementation step: store funds command results

On 2026-12-18, read-only inspection found transfer migrations through V6. The existing outbox_event requires a transfer_id linked to transfer_record. A funds command may succeed or be rejected without a transfer record, so the user will create funds_command_result in transfer_db with V7__create_funds_command_result.sql. The table uses command_id as the primary key and stores saga_id, event_type and JSONB payload. The created_at and nullable published_at columns let the same row serve as the result Outbox. A rejection can be stored even when there is no reservation row.

On 2026-12-18 the user reported that the V7 check worked. Source inspection confirmed the SQL and found the file saved with lowercase v7. Verify the V7 script and success in transfer_db. If version 7 is absent, correct the file to uppercase V7 and restart. Current manual step adds FundsCommandResult and FundsCommandResultRepository in transfer.reservation, with a JdbcTemplate lookup by command_id and a plain insert of the JSONB result. The primary key guards the original result and an insert conflict should propagate through the future service transaction. Compile transfer-service. The receiving service will replay the stored outcome on duplicates and commit a successful funds change and its stored result together before the listener is wired.

### Active implementation step: handle a successful reserve command

On 2026-12-18 the user reported completing the handler. Source confirms the lookup and success result write. The saved handle method lacks its transaction annotation and passes commandId as the first reserveFunds argument. The current manual step adds READ_COMMITTED @Transactional to handle and passes sagaId to reserveFunds. Keep commandId for deduplication and result storage. Compile before continuing to durable rejections. No build or runtime checks were performed by the assistant.

On 2026-12-18 the user replied done to the repository step. Source confirms uppercase V7 and saved findByCommandId and insert methods. Compilation remains user-reported. Add ReserveFundsCommandService.handle with a READ_COMMITTED transaction, reuse FundsReservationService, and return a matching stored outcome before calling the funds service. A new reserve must return RESERVED to save funds.reserved.v1. The reply JSON carries eventType, commandId and sagaId. The reservation and reply commit together. An insert conflict must propagate so that the losing transaction rolls back. Compile the module. The next small step records definitive rejections. Requeueing an existing reply and enabling messaging follow separately.

### Active implementation step — store the insufficient-funds reply

The user reported completing the rejection code. Source shows the exception is named ReserveFundsException and correctly used at both transaction boundaries. The stored event type is currently funds.reserved.rejected.v1. Use the agreed funds.reserve.rejected.v1 for the event type and its payload. The user adds one test to TransferServiceIntegrationTest with Propagation.NOT_SUPPORTED. Commit a rejection for a 20.00 request on a 10.00 account, read it from the database, raise the balance to 100.00, and replay the same command. Expect the stored rejection and zero holds. Clean up only the test rows. Results are pending and no checks were run by the assistant.

On 2026-12-18 the user reported completing the transaction and Saga ID fixes. Source confirms both. Current manual step changes only the insufficient-available-balance branch to throw ReserveFundsRejectedException with status 422 before a reservation is written. Exclude that exception from the inner reserveFunds rollback rule and catch it in the transactional command handler. Save funds.reserve.rejected.v1 with failureReason through the existing result insert. The early command-ID lookup replays the stored decision. Unexpected errors still roll back. The user compiles. Next verify that a rejected command leaves no hold, stores a result, and returns the same rejection after funds become available. Messaging remains a later step.

### Active implementation step — make a saved reply eligible for resend

The user reported the rejection replay test passed. Source confirms the test resides in ReserveFundsServiceTest and the event type matches funds.reserve.rejected.v1. Add markPendingForReplay to FundsCommandResultRepository so an already published result becomes pending by clearing published_at. Call it after validating the Saga ID of a saved result. Extend the existing integration test by marking its row published before the repeat and then checking the same row is pending again. The result publisher and listener are still pending. Next add repository operations for the result publisher. No checks were run by the assistant.

### Active implementation step — receive the reserve command

On 2026-12-18 the user requested skipping the resend test and focusing on the full Saga workflow with fewer intermediate details. Source confirms markPendingForReplay and its call are saved. Its test is deferred at the user's request. Use one business handoff per step. Add a local-profile transfer listener for transfer.funds.reserve.v1 that decodes the command and calls the existing ReserveFundsCommandService.handle. In the local run, the user follows an existing queued Saga ID and checks its stored outcome in transfer_db. For a successful reservation expect funds.reserved.v1. The next handoff sends that outcome back to deposit-service. Listener implementation and runtime results are pending. The assistant did not run services or tests.

### Active implementation step — give deposit-service a results queue

The user reported completing the receive step. Source confirms ReserveFundsListener is saved. Specific database output was not supplied. Add one Declarables bean to the existing deposit SagaRabbitTopologyConfig, using the existing durable direct banking.events exchange, a durable quorum queue deposit.funds.results, and the funds.reserved.v1 and funds.reserve.rejected.v1 routing keys. Restart deposit-service and verify the queue/bindings. Publishing saved rows from funds_command_result comes next so the same Saga's reply can reach this queue. The assistant did not start the application, publish or run tests.

### Active implementation step — publish the saved funds reply

The user requested a simpler publisher. Source shows the result queries are saved and the publisher still has the original transfer loop. Replace the previously suggested callback with two scheduled loops that directly mark their own rows after a shared sendAndConfirm succeeds. A failed send, missing acknowledgement or returned message leaves the row pending. The user applies the rewrite and checks the deposit queue in the local run. The assistant did not run the application or verify publication.

The user reported completing the results queue step. Source shows deposit declares the expected exchange, queue and bindings. The current step adds findPendingFundsResults and markFundsResultPublished to transfer's existing OutboxRepository. The publisher reuses the same confirmed publishing loop, with separate scheduled reads and publication updates for the transfer events and funds results. The result command_id supplies its stable message ID. Restart transfer with local active and observe the result in deposit.funds.results. Deposit consumption and Saga progression are the next handoff. Publication remains unverified by the assistant.

### Active implementation step — consume the reserve reply

The user reported completing the publisher rewrite. Source confirms the two direct loops, with no queue output supplied. The current step adds a local-profile deposit listener for deposit.funds.results. It maps a reserve success to CREATING_DEPOSIT and a definitive reserve rejection to FAILED with its reason. A single guarded repository update requires RESERVING_FUNDS and the matching original reserve Outbox row by command ID, Saga ID and event type. The user observes the same Saga through the status endpoint. The next step creates the pending contract. Runtime verification remains pending.

### Active implementation step — create the deposit contract table

The user reported completing reserve result handling. Source confirms the listener and guarded update. The current step adds deposit V3 with one contract per Saga via a local foreign key and primary key. Persist initiator_sub, amount, currency, term_months, PENDING/ACTIVE/CANCELLED, created_at and nullable activated_at. The user applies V3 and verifies its Flyway entry. The next transaction creates a PENDING contract, advances to CAPTURING_FUNDS and enqueues CaptureFunds together. Activation time is set after confirmed capture. Migration remains unverified by the assistant.

### Active implementation step — prepare capture

The user reported completing deposit V3. Source confirms the migration schema and uppercase filename. The current step adds DepositSagaService.prepareCapture and repository operations. A conditional CREATING_DEPOSIT to CAPTURING_FUNDS update claims the Saga, then the service reads the Saga and writes a PENDING contract and funds.capture.v1 Outbox command in the same transaction. The command carries commandId, sagaId, accountId, initiatorSub and eventType. The user compiles. The capture route and the trigger for Sagas waiting in CREATING_DEPOSIT come next. No migration, build or runtime checks were run by the assistant.

### Active implementation step — queue the capture command

The user reported completing prepareCapture. Source confirms the transaction and three writes. The current step binds funds.capture.v1 on banking.commands to durable quorum queue transfer.funds.capture.v1. Add a local scheduled worker that reads up to 20 CREATING_DEPOSIT Saga IDs and calls prepareCapture individually, including any Saga already waiting after restart. The user observes the same Saga as CAPTURING_FUNDS, a PENDING contract and a Ready capture command. The next handoff enables transfer consumption and persists the capture result. No services or tests were run by the assistant.

### Active implementation step — capture the funds

The user reported completing capture command routing and scheduling. Source confirms the route and worker. Add deposit.funds.capture.results on banking.events for funds.captured.v1 so the reply waits for the activation listener and stays separate from the reserve listener. Add a local CaptureFundsListener in transfer-service. Its transaction looks up the command result, requeues a matching saved result on replay, and otherwise calls the existing captureFunds and inserts funds.captured.v1. The existing result publisher sends the stored reply. Start deposit first to declare the binding and transfer second to consume. The expected observations are a CAPTURED reservation and a Ready capture reply. Next consume that reply to activate the contract and complete the Saga. Runtime checks are pending.

### Active implementation step — activate the deposit

The user reported completing capture handling. Source confirms the transfer capture listener and deposit reply route. The current step adds a local CaptureFundsResultListener and DepositSagaService.completeAfterCapture. Match funds.captured.v1 to the original funds.capture.v1 Outbox command for a Saga in CAPTURING_FUNDS. The guarded completion update and the PENDING to ACTIVE contract update with activated_at share one database transaction. If activation does not update a contract, throw so the Saga update rolls back and the message can be retried. There is no separate commit for ACTIVATING_DEPOSIT in this path. The user observes the same Saga as COMPLETED with its contract ACTIVE. This verifies only the successful flow after feedback; compensation and remaining recovery checks follow.

### Active implementation step — prepare compensation

After the activation instructions the user asked to continue. Source confirms activation wiring, and no runtime output was provided. For a new Saga with a hold and a definitive business rejection before capture is queued, add deposit's prepareRelease transaction. A guarded CREATING_DEPOSIT to RELEASING_FUNDS update records the reason and competes with prepareCapture. Cancel a PENDING contract if present and save funds.release.v1 in the same transaction. Capture and release use the same command payload structure and a distinct command ID per command. FAILED waits for release confirmation. Compile first, then connect the release route, consumer and reply before exercising the rejection branch on a new Saga. No public cancellation API is part of this step.

### Active implementation step — connect the release command

The user reported completing prepareRelease. Source confirms the guarded transaction and release Outbox write. The current step adds transfer.funds.release.v1 for funds.release.v1 on banking.commands and deposit.funds.release.results for funds.released.v1 on banking.events. Reuse the transactional capture listener as CaptureAndReleaseFundsListener with both queues, selecting the existing captureFunds or releaseFunds based on event type. Replay and result persistence stay in the same transaction, and the existing publisher forwards funds.released.v1. Restart deposit before transfer to declare the queues. Next wire deposit's confirmed release to FAILED, then trigger a controlled new compensation run. Runtime checks are pending.

### Active implementation step — confirm compensation

Source confirms the release queue routes and transactional capture/release listener are saved. The user now adds a guarded deposit update and handles funds.released.v1. Only RELEASING_FUNDS with the matching original release command and a cancelled or absent contract can transition to FAILED. The original failure reason is preserved. Reuse the capture reply listener with a separate release queue method and the common reply shape. Next run a new deposit through a deliberate pre-capture decline to observe RELEASED and FAILED. The assistant did not run services or tests.

### Active implementation step — run the compensation path

The user reported completing the release reply step. Source confirms the listener and guarded FAILED update. In the local debugger pause only the worker thread just before prepareCapture for the new idempotency key deposit-release-demo-001. Post a fresh 20 CNY deposit, call the existing prepareRelease from the breakpoint to simulate a definitive pre-capture decline, observe RELEASING_FUNDS, then resume. Verify RELEASED in transfer_db and FAILED with the original reason in deposit_db for the same Saga. The expected runtime result is pending. No code changes or new endpoint are needed to trigger the demonstration.

### Active implementation step — retry published commands awaiting a result

Source inspection confirms that the local DepositSagaWorker runs every ten seconds and requeues commands published at least 30 seconds earlier if their Saga is still waiting at the corresponding reserve, capture or release stage. The existing publisher resends the same Outbox row with the same command ID and payload. The user reported that the local reserve retry scenario worked. Capture and release timeout scenarios have no separate run results. The assistant did not run services or tests.

### Active implementation step: save a reserve command

Guidance provided on 2026-12-16: manually add deposit.outbox.OutboxRepository with insertReserveFunds(DepositSaga), using the existing JdbcTemplate/jsonb_build_object pattern. Persist funds.reserve.v1 with one newly generated UUID as both Outbox.id and payload.commandId; payload also contains eventType, sagaId, accountId from sourceAccountId, initiatorSub, numeric amount and currency. Generate this identity only for creation of a new logical command; subsequent publication retries reuse the stored row and payload, never call the insert method again. No extra validation or dependencies are needed for this repository step.

The user replied "done" to the repository/compile step on 2026-12-16; record completion/compilation as user-reported without raw output. Read-only inspection confirms the repository matches the guidance and startDeposit is not yet wired. Current small step: constructor-inject deposit.outbox.OutboxRepository into DepositSagaService, then call insertReserveFunds only after insertIfAbsent(saga) returns true, before returning the new Saga. Retain the existing READ_COMMITTED transaction and replay branch; do not swallow Outbox errors. Both writes should share the same local transaction; rollback behavior remains untested. The user compiles this wiring, then the next step uses a fresh request key to verify one Saga/one command and repeated-request reuse, followed by rollback verification. Old Sagas without commands are not automatically backfilled. The assistant maintained documentation only and did not edit business code or execute checks.

### Active verification step: new request and HTTP replay

On 2026-12-16 the user replied "done" to service wiring/compilation; record user-reported completion without raw output. Source inspection confirms constructor injection, insertReserveFunds only in the successful new-Saga branch, the existing READ_COMMITTED transaction and unchanged replay branch. No runtime persistence or rollback verification has been performed by the assistant.

Current manual step: restart deposit-service and POST /api/deposits as Alice using a fresh request key (deposit-outbox-001 if unused), sourceAccountId=00000000-0000-0000-0000-000000000001 and amount=20.00. Expect 202 and RESERVING_FUNDS. LEFT JOIN the returned Saga ID to outbox_event in deposit_db; expect one joined row, funds.reserve.v1, Outbox.id matching payload.commandId and published_at null. Repeat the identical HTTP request with the same identity/key/body; expect the same Saga ID, the same command ID and still one joined row. Results remain pending. Old Sagas are not backfilled. Publication and funds operations are not connected yet. After this checkpoint, verify Outbox-error rollback before publication work; successful inserts alone do not prove rollback atomicity.

### Active verification step: rollback on an Outbox failure

The user replied "as expected" to the new-request and HTTP-replay checkpoint on 2026-12-16. Record expected persistence/replay behavior as user-reported; no raw HTTP/SQL output or independent runtime verification is available.

Next manual step: add spring-boot-starter-test to the deposit module using the existing transfer dependency pattern, then add DepositSagaIntegrationTest. Use SpringBootTest MOCK and no test-owned transaction. A MockitoSpyBean calls the real insertReserveFunds and then throws a runtime exception, following the existing transfer test pattern. Assert the real database has neither Saga nor Outbox rows for the unique random test initiator; finally clean up only that identity's rows, Outbox before Saga. This tests rollback after real writes but before commit and would catch a removed/separated service transaction. It adds no production validation and does not replace the database with a mock. Run the named test; the current implementation is expected to pass, but results are pending. Publication work follows confirmation. The assistant has not edited business code, run tests or modified the database.

### Active implementation step: read pending commands

On 2026-12-16 the user reported the rollback integration test "passed" without raw output; the assistant did not execute it. Source inspection confirms the test matches the intended real-write-then-fail pattern and has no test-owned transaction.

Current small manual step: add deposit.outbox.PendingOutboxEvent(UUID id, String eventType, String payload) and OutboxRepository.findPendingOutboxEvents(), reusing the transfer pattern. Select published_at IS NULL, order by created_at and id, limit 20, and read JSONB as text. Preserve the original id/payload for publication retries; no new command ID, publication timestamp update or Saga transition occurs in this read. The user compiles; implementation/compilation results are pending. Next prepare publication marking and RabbitMQ wiring. Actual publication marking must wait for broker confirmation with no unroutable return; broker acceptance still does not confirm the money operation. No business edits or checks were performed by the assistant.

### Active implementation step: publication marker

On 2026-12-16 the user requested continuation. Source inspection confirms PendingOutboxEvent and findPendingOutboxEvents match the previous guidance; no explicit compilation/runtime result was supplied for that step.

Current small manual step: add OutboxRepository.markPublished(UUID commandId), updating published_at to CURRENT_TIMESTAMP only where id matches and published_at IS NULL. Repeating the mark leaves the original timestamp unchanged. The user compiles; implementation/compilation remains pending. Do not call it or manually mark real pending commands yet. A future publisher calls it only after positive broker confirmation and no unroutable return; failures/unknown outcomes stay pending. Publication does not change the Saga state or confirm funds reservation. Next add RabbitMQ dependency/connection setup, then durable queue bindings and confirmed publication incrementally. No business code was edited and no checks were run by the assistant.

### Active implementation step: RabbitMQ connection setup

On 2026-12-16 the user reported "done, next" after markPublished/compilation guidance. Source inspection still finds only insertReserveFunds and findPendingOutboxEvents in the saved OutboxRepository; markPublished is absent. Record user-reported completion separately from saved source, and remind the user to save the previous method before publisher wiring.

Current small manual step: add spring-boot-starter-rabbitmq to deposit pom and merge spring.rabbitmq into the existing YAML spring block, following transfer-service's local settings: localhost:5672, RABBITMQ_USER default banking_app, RABBITMQ_PASSWORD default rabbit, banking-lab vhost, 3s connection timeout, correlated confirms, publisher returns and template mandatory. Reload Maven, restart deposit-service and inspect GET /actuator/health for components.rabbit.status=UP. This checks an actual connection, not just successful startup. Configuration/runtime results remain pending. No Saga topology, publisher or funds consumer is wired. Next declare durable Saga command exchange/queue/binding, then implement confirmed publication with markPublished present. The assistant did not edit business code/configuration, run services or call endpoints.

### Active implementation step: reserve-command topology

On 2026-12-16 the user reported the RabbitMQ connection check worked as expected. Source confirms the deposit RabbitMQ dependency and matching local connection settings, but no independent health call was made. The saved repository still lacks markPublished; track this prerequisite before publisher wiring rather than treating it as implemented.

Current small manual step: add deposit.messaging.SagaRabbitTopologyConfig declaring durable direct exchange banking.commands, durable quorum queue transfer.funds.reserve.v1, and a binding with routing key funds.reserve.v1. Follow the existing transfer topology pattern; no profile/scheduling requirement is added in this step. Declare the receive queue before publication so commands can wait while the future transfer consumer is stopped. Only the reserve route is created now. Restart deposit-service and inspect exchange/queue/binding in the banking-lab vhost at localhost:15672. An empty queue and no consumer are expected because publishing/consumption are not connected. Results remain pending. Next ensure markPublished exists and wire confirmed publication with unroutable-return checks. No business code, service or broker changes were executed by the assistant.

### Active implementation step: prepare the deposit publisher

Latest source check on 2026-12-16: deposit OutboxPublisher and markPublished are now saved, with the correct command exchange. The user requested an explanation in Chinese; no compilation or runtime result was supplied and no new implementation step is advanced. Explain read/send/confirm/mark, scheduling and local-profile prerequisites, stable command identity versus per-attempt confirmation correlation, ack and return checks, retry/interrupt handling, duplicate delivery after a crash, and the distinction between broker acceptance and funds completion. Application source still has no EnableScheduling; activation and queue/Outbox/Saga verification remain the next manual step after compilation confirmation.

On 2026-12-16 the user reported the topology was "all good" without raw UI evidence. Source confirms the intended topology, but markPublished is still absent, there is no deposit publisher and the application does not enable scheduling.

Current small manual step: save the previously guided markPublished method, then copy transfer.outbox.OutboxPublisher into deposit.outbox. Change its package, replace the RabbitTopologyConfig import with deposit.messaging.SagaRabbitTopologyConfig, and send to SagaRabbitTopologyConfig.COMMAND_EXCHANGE. Retain the existing persisted message ID/payload, persistent delivery, fresh CorrelationData per send attempt, five-second ack wait, unroutable-return check, error retry behavior and interrupt handling. Keep @Profile("local") and @Scheduled unchanged. Compile only; scheduling stays off in this step. The method/code and compilation results are pending, not verified.

Next enable scheduling and activate local only in the application run configuration, keeping default test runs free of the publisher. Verify queued command, non-null published_at and unchanged RESERVING_FUNDS state. Sending and marking are not one distributed transaction: a failed mark/crash may resend the same command, so receiver deduplication remains required. The assistant did not edit business code, start services or send messages.

### Active verification step: enable publication and inspect delivery

On 2026-12-16 the user confirmed understanding and requested continuation. Read-only source confirms the saved publisher, correct exchange and markPublished; Application still lacks EnableScheduling. Compilation/publication has not been independently verified or reported.

Current manual step: add EnableScheduling to DepositServiceApplication and activate local with --spring.profiles.active=local in the application run configuration's program arguments only. Do not make local the default YAML/test profile. Build/restart the application. Existing pending Outbox rows will be published automatically; a new request is not required. After roughly 5–10 seconds inspect Published event log, non-null published_at for the selected Saga's command, and Ready messages in transfer.funds.reserve.v1 in the banking-lab vhost. The Saga must remain RESERVING_FUNDS because no funds consumer/result handling is wired. There may be several queued commands from earlier pending rows; do not require exactly one message. Results remain pending. Next prepare safe idempotent transfer-side handling and durable outcomes before enabling funds consumption. The assistant did not build, run, publish or query the database.

### Existing-code mapping: local contracts and coordinator gaps

Read-only inspection on 2026-12-16 confirms deposit-service still has only request creation/query business code, Saga V1 and Outbox V2 migrations. There is no contract table or lifecycle implementation, Saga state UPDATE, funds-result listener/correlation/deduplication, command publisher or restart recovery. State names in the SQL CHECK constraint do not implement transitions. Keep the existing API, Saga persistence and transfer money methods.

| Missing local work | Rule to implement later |
| --- | --- |
| Create a PENDING contract after confirmed reservation | One contract per Saga; persist contract and outgoing capture command with the Saga progression in one local transaction |
| Activate after confirmed capture | Commit ACTIVE and COMPLETED together; recover forward on transient local errors |
| Cancel before capture after a definitive business rejection | Commit cancellation, failure reason, RELEASING_FUNDS and release command together; FAILED requires matching release confirmation and cancellation/absence |
| Result handling and recovery | Correlate original command and Saga; guard transitions; recover pending commands/local work after restart without treating timeout as rejection |

This completes source mapping, not implementation or end-to-end verification. Local intermediate states do not automatically require separate committed transactions; resolve their persistence at the relevant implementation step while keeping required atomic work together.

### Existing-code mapping: initial request / RESERVING_FUNDS

Source inspection on 2026-12-16 confirms the following; no business code was changed and no tests or services were run by the assistant.

| Rule | Existing implementation | Remaining gap |
| --- | --- | --- |
| Identity comes from the authenticated user | DepositController uses JWT subject | Keep this boundary |
| A new request starts in RESERVING_FUNDS | DepositSagaService.startDeposit inserts the Saga inside a local transaction | Save the original ReserveFunds command in the same transaction when the new insert succeeds |
| Repeated HTTP requests return the original Saga | Repository insert conflict handling plus service comparison of account and numeric amount | Keep the replay branch; it must not create a new logical command |
| Sending is not reservation success | Current code does not advance the state | Add publication and a matching confirmed-result handler later |
| Pending work survives restart | Saga row is durable; V2 Outbox schema exists in source | Command persistence, result correlation and recovery are not wired |

The V2 file contains a UUID Outbox primary key, local Saga foreign key, JSONB payload, publication timestamp and unique (saga_id, event_type). Its database application remains unverified. There is no deposit Outbox Java implementation yet. The HTTP idempotency key prevents another Saga for the same request; a future persisted command ID identifies retries of the same cross-service operation. Next small mapping step: inspect transfer-service.reserveFunds, retaining its money logic while identifying the missing durable command-result replay boundary.

### Existing-code mapping: reserveFunds receiving side

Read-only inspection on 2026-12-16 confirms reserveFunds has a READ_COMMITTED transaction, account row lock, owner check, matching-request replay by Saga ID, available-balance calculation subtracting active holds, and a RESERVED insert without changing posted balance. Keep these money operations and existing checks; no business code was changed or tests/services run.

The replay helper returns the current reservation record, which may now be CAPTURED or RELEASED. This is not a durable record of the original command's outcome. Rejections currently throw exceptions without recording a replayable rejection. A future receiving transaction must persist successful money changes with the command outcome and outgoing result; duplicate command IDs must restore delivery of the original outcome without rerunning the decision. Definitive business rejections also need durable outcomes: a previously rejected command must not become successful merely because funds arrived before a retry. Temporary infrastructure errors remain retryable, not business rejections. The current Outbox Java repository handles transfer.completed.v1 only; funds-command consumption and outcomes remain unwired.

Source now shows releaseFunds rejects a disallowed transition using ResponseStatusException/409, superseding the older IllegalStateException source note. This is source evidence only; deferred validation/tests remain unverified. Next small mapping step: captureFunds/releaseFunds and their guarded reservation transitions, followed by local-contract/coordinator/recovery gaps before implementation resumes.

### Existing-code mapping: captureFunds and releaseFunds

Read-only source inspection on 2026-12-16 confirms both methods use a READ_COMMITTED transaction and account row lock. No business code changes or test/service executions were performed.

| Operation | Existing money behavior to keep | Saga meaning after a matching confirmed outcome |
| --- | --- | --- |
| captureFunds | Return an already-CAPTURED record; otherwise conditionally change RESERVED to CAPTURED and subtract the stored reservation amount from posted balance in the same transaction | CAPTURING_FUNDS can advance toward activation; capture alone does not establish COMPLETED |
| releaseFunds | Return an already-RELEASED record; otherwise conditionally change RESERVED to RELEASED without changing posted balance | RELEASING_FUNDS can finish as FAILED only with local contract cancelled/absent and no captured funds |

Both SQL updates require status=RESERVED, so neither operation can reverse the other's committed terminal reservation state. These are reservation states, not Saga terminal states. Keep the current money methods and SQL. Missing coordination includes stable command-result recording/replay, an outgoing result committed with successful money changes, and deposit-side correlated outcome handling with guarded state transitions. If capture committed but delivery failed, retry the same command and restore its result without another debit; do not release on a timeout. Source review is not a new passing test report; deferred validation remains deferred.

Next small mapping step: local deposit contract creation/cancellation/activation, Saga state progression and restart recovery gaps. Resume coordination implementation after that mapping.

### Step 1: normal-path state meanings

State names describe work still in progress, rather than proof that an operation has succeeded.

| Current state | Waiting for | Confirmed success leads to | Next action |
| --- | --- | --- | --- |
| RESERVING_FUNDS | Funds reservation | CREATING_DEPOSIT | Create the pending deposit contract locally |
| CREATING_DEPOSIT | Pending contract creation | CAPTURING_FUNDS | Save the capture command with the local state change |
| CAPTURING_FUNDS | Funds capture | ACTIVATING_DEPOSIT | Activate the funded contract locally |
| ACTIVATING_DEPOSIT | Contract activation | COMPLETED | Return the completed outcome on status queries |

Sending a command does not establish success. Cross-service progress requires a matching confirmed outcome; local progress requires the corresponding local work to commit. Full failure/compensation/timeout/terminal guards will be filled in subsequent steps before mapping implementation. Whether each intermediate local state needs a separate committed transaction will be resolved during that mapping, without assuming every state requires a new message or service.

### Step 2: compensation rules

Compensation is a new local business transaction reversing an already committed effect. Releasing a hold does not refund captured funds.

| Confirmed situation | Required action | Saga state |
| --- | --- | --- |
| The reservation command was definitively rejected and created no hold | Record the rejection; no release needed | FAILED |
| Funds are reserved, capture is confirmed not performed, and a later business step is definitively rejected | Cancel any local PENDING contract, record the original failure, and save ReleaseFunds with the local state change | RELEASING_FUNDS |
| The matching release outcome confirms the hold is released, and the contract is cancelled or does not exist | Finish compensation | FAILED |
| Release is temporarily unavailable or its result is unknown | Keep recovery work pending | RELEASING_FUNDS |
| Capture already succeeded, but activation has not | Recover activation forward; release cannot undo capture | ACTIVATING_DEPOSIT |

The concrete example is a 20 CNY reservation followed by a definitive deposit-creation rejection. The Saga remains RELEASING_FUNDS from the compensation decision until release is confirmed. Sending ReleaseFunds, broker acknowledgement or exhausting a retry counter is not proof of completed compensation. When local cancellation is needed, its completion is also required before FAILED. No timeout alone initiates this branch; unknown outcomes are covered in Step 3.

### Step 3: timeout and restart recovery

A timeout means the outcome is unknown. Keep the current pending state; do not infer a business rejection, release funds or mark FAILED from silence alone. Broker publication confirmation is not confirmation of the business operation.

For this exercise, use retry of the original command with replay of the durable outcome as the initial recovery strategy. A separate remote status-query API is not required at this stage. Reuse the Saga ID, original command ID and original business parameters. A receiver that already processed the command must make its recorded success or rejection result available again without repeating the money operation; dropping a duplicate command without restoring result delivery is insufficient.

| Persisted state | Recovery work |
| --- | --- |
| RESERVING_FUNDS | Retry the original ReserveFunds command and await its recorded result |
| CREATING_DEPOSIT | Retry local pending-contract creation without creating a second contract for the Saga |
| CAPTURING_FUNDS | Retry the original CaptureFunds command and await its recorded result |
| ACTIVATING_DEPOSIT | Retry activation of the same funded contract |
| RELEASING_FUNDS | Retry the original ReleaseFunds command and ensure any required local contract cancellation completes |

After restart, recover from persisted Saga state and durable commands/results rather than resetting the Saga or depending on an in-memory timer. Unpublished Outbox records must be sent, and pending Sagas still need an outcome-recovery path even when their commands were previously published. Wait between retries; prolonged failure stays visibly pending rather than becoming a fabricated terminal result.

Example: capture of 20 CNY commits, but its result has not reached the orchestrator. The Saga remains CAPTURING_FUNDS. Retrying the same command replays CAPTURED without another debit; receiving that confirmation allows progression to activation. The timeout does not authorize ReleaseFunds. These are agreed design rules, not an implemented recovery mechanism.

### Step 4: terminal-state rules and late results

COMPLETED requires confirmation that the matching funds reservation was captured and that the corresponding Saga contract is ACTIVE. Commit local activation and the final Saga state atomically. Sending capture or activation work does not meet these conditions.

FAILED is permitted only after a definitive recorded reservation rejection with no hold or capture, or after a confirmed release with no capture and the local pending contract cancelled or absent. No money may remain reserved and no active contract may remain. Once capture succeeded, unfinished activation remains a forward-recovery problem, not a FAILED outcome. A timeout, exhausted retry counter or failure_reason value alone cannot establish a terminal state.

A result can advance the workflow only if its Saga and original command match and the current state allows that transition. Apply the transition atomically so competing handlers cannot each start the next step. Already processed duplicate outcomes and obsolete earlier-stage outcomes must not repeat local effects or create another logical command. An obsolete outcome is one whose effects have already been handled or superseded by confirmed later facts, not any arbitrary message arriving in an unexpected state.

| Saved state and incoming result | Required behavior |
| --- | --- |
| CAPTURING_FUNDS receives a duplicate FundsReserved already handled | Keep state; do not create another contract or capture command |
| COMPLETED receives the matching duplicate FundsCaptured | Keep COMPLETED; no new debit or activation |
| FAILED after confirmed release receives an old FundsReserved from before that release | Keep FAILED; do not reopen the reservation or deposit |
| FAILED receives a genuine capture confirmation contradicting recorded failure | Record and investigate/reconcile the inconsistency; do not silently discard it or automatically change terminal state |

Normal duplicate delivery never reopens a terminal Saga. Conflicting evidence is not an ordinary duplicate; preserve it for resolution. These rules remain design guidance, not claims that current handlers enforce them.

## Manual learning checkpoints

Each checkpoint is broken into smaller instructions in chat. Only mark it complete after reviewing the user's verification results.

- [x] 1. Service skeleton: add services/deposit-service as a root Maven module, use the existing parent and Java package com.example.banking.deposit, and compile. Initially use only webmvc and actuator; no database or messaging configuration yet. User reported completion on 2026-12-15; compile not independently executed by assistant.
- [x] 2. Persistence: create a separate database/user, add JDBC/PostgreSQL/Flyway using existing project conventions, and verify migrations. Add reservation storage in a new transfer-service migration; never edit applied migrations. Database setup, health and both migrations verified by user report.
- [ ] 3. Funds operations: implement reserve, release and capture in transfer-service with account locking. Verify insufficient funds, concurrent reservations, ordinary transfers respecting holds, duplicate commands and capture-versus-release races.
- [ ] 4. Deposit request and state: create an authenticated request endpoint, durable Saga record and status query. Verify ownership, input constraints and request idempotency.
- [ ] 5. Messaging and coordination: add explicit command/result routing, Outbox publishing and transactional consumer deduplication. Verify local business changes and message records roll back together on failure.
- [ ] 6. Successful flow: request a deposit, observe reservation, capture and activation; confirm exactly one debit and one active contract.
- [ ] 7. Compensation: deterministically reject contract creation before capture, confirm cancellation and full reservation release; retry failed compensation after restart.
- [ ] 8. Recovery: replay commands/results, restart services at intermediate stages, interrupt delivery and simulate a lost capture result. Confirm no double debit, no release after capture, and eventual activation after funding.
- [ ] 9. Review: document observed outcomes, remaining limitations and resume the paused TLS work when requested.

## First verification

From the repository root, the user runs:

```powershell
mvn -pl services/deposit-service -am compile
```

Expected: BUILD SUCCESS with deposit-service included in the reactor. This proves module compilation only, not startup, database connectivity or Saga behavior.

## Current next step

Current rule-first step is terminal conditions and duplicate/late-result handling (Step 4). The four rule topics have now been explained, without implementation verification. Next map existing code in small pieces, starting with request creation and RESERVING_FUNDS; keep existing implementations and identify missing coordination instead of rewriting them.

Current rule-first step is timeout/restart recovery (Step 3). Use original-command retries and durable result replay; cover terminal rules next. Compensation guidance has been provided, while code mapping and coordination implementation remain deferred. No runtime recovery implementation or validation is claimed.

Normal-path rule checkpoint: user said the state transitions are understood. Current step is compensation only (Step 2 above), including RELEASING_FUNDS and confirmed release before FAILED. Next cover timeout/restart recovery separately, followed by terminal rules. No business-code mapping or coordination implementation yet.

User-directed rule-first order now takes priority: review only the normal-path state table in Step 1 above. Then cover compensation, timeout/restart recovery and terminal rules in separate small steps. Map existing code only after the rules are complete; resume coordination implementation afterwards. Existing implementation stays intact, and V2 migration outcome remains unreported.

User confirmed the workflow explanation is clear and requested continuation. Resume the deposit Outbox migration: manually create V2__create_outbox_event.sql with a local Saga foreign key, UNIQUE(saga_id, event_type), JSONB payload, created/published timestamps and the unpublished partial index, matching the existing transfer Outbox conventions. Restart deposit-service and confirm version 2 / success true in deposit_db.flyway_schema_history. Migration outcome is pending; no assistant business files or migration execution. Atomic reserve-command insertion follows. Existing Sagas do not automatically receive commands from this schema-only migration.

Explanation before implementation: user asked for the actual two-service workflow and how Saga applies before receiving the next coding step. Explain deposit-service as durable orchestrator/contract owner and transfer-service as funds owner; reserve command/result → local pending contract → capture command/result → local activation, using RabbitMQ and per-service atomic business/deduplication/Outbox transactions. Definitive pre-capture failure releases the hold; unknown outcomes are retried/queried; confirmed capture recovers forward. Distinguish current implemented HTTP/state/funds components from the not-yet-connected messaging workflow. User has not reported creating V2. Resume the Outbox migration after this conceptual discussion.

GET/logging checkpoint: user reported the result as expected after SQL logging and the GET instruction, without raw logs/status/body; record as user-reported normal behavior, not assistant verification. Source confirms GET mapping and ownership-filtered lookup. Continue with messaging/coordination; remaining funds checks stay deferred, and API boundary/security/replay cases have not all been verified. Next manually add deposit-service V2__create_outbox_event.sql, following transfer-service's existing Outbox: UUID id, local saga_id foreign key, event_type, JSONB payload, created_at, nullable published_at and an unpublished partial index. Restart and confirm Flyway V2 success. Next wire a reserve command into the same transaction as first Saga insertion; RabbitMQ publication and consumption follow. No migration or message has been created by the assistant.

First POST evidence: user supplied the response body for Saga 2e517a31-0ded-484f-9580-8660ed6c7dfa, Alice initiator 07dfa160-f341-4d62-8375-a2cda263c8d7, account 00000000-0000-0000-0000-000000000001, amount 20.00 CNY, term twelve months, key deposit-demo-001, state RESERVING_FUNDS and null failureReason. HTTP status was not supplied; assistant has not called the API or independently queried persistence. Use these actual values rather than the earlier sample request. Next manually add service getDeposit using findById plus initiator ownership filtering (404 for missing or another user's Saga), then GET /api/deposits/{id} using JWT subject. Compile, restart and GET this Saga with Alice's access token; expect 200 and the same record. Messaging remains unconnected, so the state stays pending.

Audience evidence: user supplied decoded Alice token claims showing deposit-service in aud, the configured local banking-lab issuer and banking-lab-cli azp. Claims were inspected only; signature and endpoint acceptance have not been verified. Token lifetime is five minutes (expiry 2026-12-16 16:03:59 Asia/Shanghai); obtain a fresh token if expired. Next manually start/restart DepositServiceApplication and POST http://localhost:8084/api/deposits in Postman with the encoded access token, Idempotency-Key deposit-demo-001, Alice's existing source account ID and amount 1000.00. Expect 202 with generated Saga ID and RESERVING_FUNDS. This currently persists the request; reserve messaging is not connected. HTTP and persistence results await user feedback; assistant has not executed them.

Controller annotation checkpoint: user replied done; source confirms all three routing annotations are now present. Compilation is user-reported only; endpoint runtime remains unverified. Next manually configure local Compose Keycloak at localhost:18080, realm banking-lab: add an Audience mapper to existing banking-lab-cli dedicated scope, custom audience deposit-service, no client audience, access token on, ID token off. Keep existing audience mappers. Obtain a fresh Alice user access token with the existing Postman Authorization Code + PKCE flow and inspect aud locally for deposit-service. Do not share the full token. First authenticated POST and service/database verification follow after this token checkpoint.

POST wiring correction: user replied done to controller/compile guidance; recorded as user-reported compilation. Source confirms validation dependency and controller method body, but DepositController lacks @RestController and @RequestMapping("/api/deposits"), and startDeposit lacks @PostMapping. The endpoint is therefore not registered in current source; compilation cannot establish routing. Next manually add those three annotations and imports, then compile. Keycloak audience configuration and actual POST/persistence verification follow. No assistant business edits, compilation or HTTP execution.

JWT source checkpoint: user replied done to authentication/compile instruction, recorded as user-reported compilation. Source confirms starter, issuer and deposit-service audience; SecurityConfig is under deposit.saga.security, within application scanning, with the expected stateless JWT rules. Next manually add the existing project's validation starter, DepositRequest (required sourceAccountId and positive NUMERIC(18,2) amount), and DepositController POST /api/deposits. Take the initiator from JWT, require a 1–64-character Idempotency-Key header, call startDeposit, and return 202 with the saved Saga. Keep request checks at this HTTP boundary. Compile first; Keycloak audience setup and actual POST/database verification follow. No assistant code edits, compilation or service runs.

2026-12-16: user replied done to the Saga service/compile step, recorded as user-reported compilation. Source confirms startDeposit and findByRequestKey exist; runtime persistence remains unverified. Next prepare JWT authentication for the planned HTTP endpoint: add the existing transfer-service resource-server starter, copy its SecurityConfig with the deposit package, and configure the same local Keycloak issuer plus deposit-service audience. User compiles first. Controller wiring, Keycloak audience/token setup and HTTP verification follow. The endpoint will take initiatorSub from the verified JWT. No assistant business-code edits or service execution.

Repository source checkpoint: source confirms insertIfAbsent and findById exist as guided. User requested next without an explicit compile result; no assistant compilation. Next add findByRequestKey(initiatorSub, idempotencyKey), then DepositSagaService.startDeposit with a READ_COMMITTED transaction. Construct a CNY, twelve-month Saga in RESERVING_FUNDS; return it when inserted. On request-key conflict, load the existing Saga and replay only for the same source account and numeric amount; otherwise return 409. Database uniqueness arbitrates concurrent requests. This step persists the request only; commands and Outbox follow later. Compile the module. Remaining funds checks stay deferred at user request.

Deposit model checkpoint: user replied done to the DepositSaga record/compile instruction, recorded as user-reported compilation. Source inspection confirms all nine fields match V1. Next manually add DepositSagaRepository in the same package, following existing JdbcTemplate repositories: insertIfAbsent uses ON CONFLICT (initiator_sub, idempotency_key) DO NOTHING and returns whether inserted; findById maps all nine fields and returns Optional. Database defaults supply timestamps. Compile the deposit-service module; runtime database operations are not yet verified. Request-key lookup and Saga creation follow. Remaining funds checks stay deferred as requested.

User-directed sequence change: user explicitly asked to skip the remaining validation work and move on. Defer the remaining funds-operation checks/tests and the reported twenty-test/source discrepancy; do not mark that stage fully verified. Continue with deposit-service request/state work. Source currently contains only the application entry point, configuration and V1 deposit_saga migration. Next manually add saga/DepositSaga.java, a record containing id, initiatorSub, idempotencyKey, sourceAccountId, amount, currency, termMonths, status and failureReason, then compile the module. Persistence and the request flow follow, starting each new Saga at RESERVING_FUNDS. No additional validation or business-code edits by the assistant in this step.

Verification discrepancy: user reported rejectsReleaseAfterCapture passed, but current saved source still throws IllegalStateException when releaseReserved returns false, while the new test expects ResponseStatusException/409. Record the report separately; do not mark twenty tests verified. Next manually change only the existing !released error branch to ResponseStatusException with 409, save and rerun the named test and full class (expected twenty tests). Assistant has not edited business code or executed tests. Reverse-order capture-after-release follows after this checkpoint is resolved.

User explicitly reported the repeated-capture checkpoint passed; record the nineteen-test class as user-reported passing, not assistant-executed. Source inspection confirms the new test exists. Next add rejectsReleaseAfterCapture: reserve 1000 from 1500, capture, then expect release to throw ResponseStatusException with 409 while balance remains 500 and persisted state remains CAPTURED. Current release SQL is already guarded by RESERVED, but the service throws IllegalStateException on a failed update, so expect the new test to fail on exception type first. User runs this test before changing the existing error branch to 409. The reverse order, independent transaction rollback and concurrency remain pending.

Latest checkpoint: user replied done after the capture readability refactor and whole-class test instruction; recorded as user-reported eighteen-test pass without raw output, not independently executed. Source confirms captureFunds calls checkReservationOwner while keeping its transaction, replay and conditional transition; releaseFunds retains its inline guard. Next add repeatingCaptureDoesNotDebitTwice: reserve 1000 from 1500, capture the same Saga twice, assert equal CAPTURED results, balance 500 after each call and persisted CAPTURED status. Run the full class, expected nineteen tests. Mutual exclusion, rollback outside a test-owned transaction and concurrency remain pending.

Readability refinement: source inspection now confirms captureReserved and the transactional captureFunds implementation exist. The user requests simpler validation. No repeated amount, available-balance or currency checks are present. Suggested manual refactor: extract the ownership/account/initiator guard shared with releaseFunds into one private helper; retain already-CAPTURED replay and the conditional state transition with a 409 on failure. This improves the main flow without removing money/state protections. User has not yet reported the eighteen-test run passing; assistant has not edited business code or executed tests.

Current capture step: user explicitly reported the scaffold test failed, without its failure details. Source inspection confirms captureFunds still returns null and the expected test exists. Next add FundsReservationRepository.captureReserved(UUID): boolean, conditional RESERVED→CAPTURED plus updated_at. Implement captureFunds with a READ_COMMITTED transaction: lock account, load reservation, verify owner/account/initiator in one guard, replay CAPTURED, reject failed conditional transition with 409, then update posted balance by subtracting the stored reservation amount. Both mutations commit or roll back together. Do not recalculate availability or revalidate the stored amount. Run the full class, expected eighteen tests. Release/capture exclusion, duplicate capture, rollback without a test-owned transaction and concurrency remain unverified. Source still shows IllegalStateException on release update failure; the later captured-release rejection test must resolve this to the planned 409.

Previous capture setup:

Latest checkpoint: user replied done to the seventeen-test checkpoint; recorded as user-reported pass, not independently executed. Next add captureFunds(UUID sagaId, UUID accountId, String initiatorSub): FundsReservation as a null-returning scaffold and capturesReservedFunds in the existing integration class. Balance 1500 and reservation 1000 must become balance 500 and CAPTURED, with no active hold remaining for that Saga/account. First run only the new test and observe assertNotNull failure; then implement atomic debit and reservation transition. Capture does not accept a caller-supplied amount: use the stored reservation amount. Respect the user's preference for minimal, clearly justified checks. After implementation, expected whole-class count is eighteen.

Previous checkpoint:

User replied done to the fifteen-test checkpoint; recorded as user-reported pass. Source inspection confirms the combined ownership/account matching guard is present before RELEASED replay and the transaction annotation is restored. Update failure still throws IllegalStateException; complete the previously instructed change to a 409 ResponseStatusException. Next add repeatingReleaseDoesNotChangeBalance and lateReservationDoesNotReopenReleasedFunds: repeated release returns the same RELEASED record; delayed reserve with the original Saga/request returns RELEASED and never recreates a hold. Assert persisted status and unchanged balance. Expected full class count: seventeen tests. These should pass with current successful/replay paths; capture implementation follows. Concurrency, input boundaries and an independent service-transaction test remain pending.

Previous discussion:

Readability discussion: user prefers fewer repeated checks and a clear main flow. Current local releaseFunds has omitted @Transactional, ownership checks and stored-account matching. Review must restore the transaction boundary and ensure the locked account is the reservation's account before treating this implementation as ready; the existing transactional test class can mask a missing service transaction. Required/null/format validation should be centralized at the HTTP/MQ boundary when that boundary is implemented; it is not present yet. Conditional UPDATE plus a 409 on failed transition can avoid a separate Java RESERVED-state check while retaining safe state transitions. Thirteen tests are the latest confirmed user report; the fourteen-test checkpoint is pending.

Prior guidance:

Current step: user replied done to the release placeholder test, interpreted as the expected assertNotNull failure without raw output. Source inspection confirms the placeholder and test exist. Next implement FundsReservationRepository.releaseReserved(UUID): boolean using an UPDATE guarded by status=RESERVED, setting RELEASED and updated_at. Implement releaseFunds in a READ_COMMITTED transaction: lock supplied account, verify owner, find reservation, verify stored account/initiator, return already RELEASED, reject other non-RESERVED states with 409, apply guarded update and return RELEASED. Missing account/reservation returns 404, wrong account owner 403, mismatched reservation 409. Release does not alter balance or require ACTIVE status. Run full class, expected fourteen tests. Duplicate release, late reserve after release, capture, precision and concurrency checks remain pending. Release is compensation after a confirmed reservation and a definitive later business rejection, not an automatic response to an unknown capture outcome.

Previous checkpoint:

Current checkpoint: user reported all nine integration tests passed after reserveFunds implementation; the assistant inspected source but did not run tests. Next add rejectsReservationWhenAvailableFundsAreInsufficient (balance 1500, hold 1000, new Saga attempts 600; expect 422, no new row and unchanged balance) and repeatingReservationDoesNotReserveTwice (same Saga holds 1000 twice; same result, one row, total active hold 1000 and balance 1500). Run the full class, expected eleven tests. These verify existing behavior and should pass without production changes. Conflict, ownership, amount boundaries, concurrency, release and capture coverage remains pending.

Previous implementation checkpoint:

Active implementation step: user reported repository compilation complete. Source inspection found missing @Repository on FundsReservationRepository; user must add it before injection. Next user adds AccountRepository.lockAccount(UUID): Optional<AccountForTransfer> using SELECT ... FOR UPDATE, then implements reserveFunds with @Transactional(isolation = READ_COMMITTED). Lock the account; check owner; replay an existing Saga only after matching account, initiator, numeric amount and currency; validate positive amount with up to 16 integer/2 fractional digits, active account and CNY; compute available funds using existing TransferRepository.sumReservedAmount; insert RESERVED without changing balance. If insertion loses a saga_id conflict, read and compare the stored reservation. Return recorded status on replay, never reopen a captured/released hold. Run the full integration class (now nine tests); result pending. Further rejection, replay, precision, and concurrency coverage follows before enabling messaging.

Previous step:

Active step: user replied done to the reserveFunds placeholder test, interpreted as the expected assertNotNull failure without raw output. Source inspection confirms FundsReservation and the null-returning service exist. Next user adds FundsReservationRepository with findBySagaId(UUID): Optional<FundsReservation> and insertIfAbsent(FundsReservation): boolean, using ON CONFLICT (saga_id) DO NOTHING, then compiles. This only adds persistence operations; reserveFunds remains unimplemented and the new behavior test remains failing. Next instruction after compilation will wire transaction, account locking, checks and persistence. Duplicate inserts must be followed by comparing stored immutable request fields in the service; ignoring a conflict alone does not establish a matching replay.

Prior checkpoint:

Latest checkpoint: user's IDE screenshot shows all eight TransferServiceIntegrationTest tests passed. This verifies the reported run of the existing transfer tests, including reserved-funds rejection; the assistant did not run them. Next manual step: create reservation/FundsReservation.java (sagaId, accountId, initiatorSub, amount, currency, status) and reservation/FundsReservationService.java with reserveFunds(UUID sagaId, UUID accountId, String initiatorSub, BigDecimal amount, String currency) returning FundsReservation. Initially return null as a test scaffold. Add reservesFundsWithoutDebitingAccount to the existing integration class, inject the new service, and expect a RESERVED result, one stored row and unchanged posted balance. Observe the expected assertion failure before implementing the method. No production reservation behavior is implemented at this checkpoint.

Previous verification context:

Latest evidence (2026-12-15): user explicitly reported the reservation test passed after changing WebEnvironment.NONE to MOCK. Recorded as user-reported verification; the assistant has not executed the test. The earlier startup failure was missing HttpSecurity because servlet security configuration was loaded in a non-web test context. Production security remains unchanged. Source inspection confirmed sumReservedAmount was placed in TransferRepository and is called by TransferService; it queries only RESERVED rows. Next: user runs the complete TransferServiceIntegrationTest to check existing transfer behavior before implementing reservation operations. Whole-class results and concurrency behavior remain unverified.

Previous checkpoint context:

User reported deposit_saga V1 and funds_reservation V6 migration verification complete on 2026-12-15. User replied done to the expected-failure test step; interpreted as confirmation of that expected failure, without raw output or independent test execution. The assistant confirmed the test exists and production code still checks posted balance only. Next: user adds AccountRepository.sumReservedAmount(UUID) returning COALESCE(SUM(amount),0) for RESERVED rows, then changes TransferService.validateBeforeBalanceUpdate to compare balance minus reservations with the transfer amount. This query stays after the existing account lock in the same transaction. User runs TransferServiceIntegrationTest; passing results remain pending. Reservation service operations and concurrency checks have not started.

First schema decisions: deposit_saga holds id (Saga ID), initiator_sub, idempotency_key (64 chars), source_account_id, amount (NUMERIC(18,2), positive), currency (CNY), term_months (12), status, failure_reason, created_at and updated_at. Unique initiator_sub/idempotency_key; no foreign key to the account in another service's database. States: RESERVING_FUNDS, CREATING_DEPOSIT, CAPTURING_FUNDS, ACTIVATING_DEPOSIT, RELEASING_FUNDS, COMPLETED, FAILED. FAILED is terminal only after a definitive reservation rejection or confirmed compensation; transient failures remain pending. The deposit contract will be stored separately in a later migration.

Reservation schema decisions: funds_reservation in transfer_db uses saga_id as primary key (one reservation per Saga), account_id references the local account table, initiator_sub, positive NUMERIC(18,2) amount, CNY currency, RESERVED/CAPTURED/RELEASED status, and created_at/updated_at. A partial account_id index covers RESERVED rows for available-balance calculation. There is no foreign key to deposit_db. Reserving leaves account.balance unchanged; capture debits it and changes status atomically; release only changes status. All money operations will serialize on the account row, and ordinary transfer validation must subtract active reservations before any reservation flow is enabled.
