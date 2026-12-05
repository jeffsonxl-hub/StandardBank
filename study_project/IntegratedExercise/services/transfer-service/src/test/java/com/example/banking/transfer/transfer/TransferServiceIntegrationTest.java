package com.example.banking.transfer.transfer;

import com.example.banking.transfer.risk.RiskClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

import com.example.banking.transfer.outbox.OutboxRepository;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
public class TransferServiceIntegrationTest {
    @Autowired
    private TransferService transferService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private RiskClient riskClient;

    @MockitoSpyBean
    private OutboxRepository outboxRepository;

    @Test
    void transfersMoneyBetweenAccounts() {
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();
        String initiatorSub = "test-initiator";

        String insertAccount = """
                INSERT INTO account (
                    id, owner_sub, display_name,
                    currency, balance, status
                )
                VALUES (?, ?, ?, 'CNY', ?, 'ACTIVE')
                """;

        jdbcTemplate.update(
                insertAccount,
                fromId,
                initiatorSub,
                "Test sender",
                new BigDecimal("1000.00")
        );

        jdbcTemplate.update(
                insertAccount,
                toId,
                "test-recipient",
                "Test recipient",
                new BigDecimal("500.00")
        );

        TransferRequest request = new TransferRequest(
                fromId,
                toId,
                new BigDecimal("100.00"),
                "CNY"
        );

        transferService.transfer(
                initiatorSub,
                UUID.randomUUID().toString(),
                request
        );

        String balanceSql = "SELECT balance FROM account WHERE id = ?";

        assertEquals(
                new BigDecimal("900.00"),
                jdbcTemplate.queryForObject(
                        balanceSql, BigDecimal.class, fromId
                )
        );

        assertEquals(
                new BigDecimal("600.00"),
                jdbcTemplate.queryForObject(
                        balanceSql, BigDecimal.class, toId
                )
        );
    }

    @Test
    void repeatingSameRequestDoesNotTransferTwice() {
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();
        String initiatorSub = "test-initiator";
        String idempotencyKey = UUID.randomUUID().toString();

        createAccount(fromId, initiatorSub, "1000.00");
        createAccount(toId, "test-recipient", "500.00");

        TransferRequest request = new TransferRequest(
                fromId, toId, new BigDecimal("100.00"), "CNY"
        );

        TransferResult first = transferService.transfer(
                initiatorSub, idempotencyKey, request
        );
        TransferResult repeated = transferService.transfer(
                initiatorSub, idempotencyKey, request
        );

        assertTrue(first.created());
        assertFalse(repeated.created());
        assertEquals(first.response(), repeated.response());
        assertEquals(new BigDecimal("900.00"), balanceOf(fromId));
        assertEquals(new BigDecimal("600.00"), balanceOf(toId));

        Long recordCount = jdbcTemplate.queryForObject("""
            SELECT COUNT(*)
            FROM transfer_record
            WHERE initiator_sub = ?
              AND idempotency_key = ?
            """,
                Long.class,
                initiatorSub,
                idempotencyKey
        );

        assertEquals(1L, recordCount.longValue());

        Long eventCount = jdbcTemplate.queryForObject("""
        SELECT COUNT(*)
        FROM outbox_event
        WHERE transfer_id = ?
          AND event_type = ?
        """,
                Long.class,
                first.response().transferId(),
                "transfer.completed.v1"
        );

        assertEquals(1L, eventCount.longValue());
    }

    private void createAccount(
            UUID id,
            String ownerSub,
            String balance
    ) {
        jdbcTemplate.update("""
            INSERT INTO account (
                id, owner_sub, display_name,
                currency, balance, status
            )
            VALUES (?, ?, ?, 'CNY', ?, 'ACTIVE')
            """,
                id,
                ownerSub,
                "Test account",
                new BigDecimal(balance)
        );
    }

    private BigDecimal balanceOf(UUID accountId) {
        return jdbcTemplate.queryForObject(
                "SELECT balance FROM account WHERE id = ?",
                BigDecimal.class,
                accountId
        );
    }

    @Test
    void rejectsTransferWhenBalanceIsInsufficient() {
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();
        String initiatorSub = "test-initiator";

        createAccount(fromId, initiatorSub, "50.00");
        createAccount(toId, "test-recipient", "500.00");

        TransferRequest request = new TransferRequest(
                fromId, toId, new BigDecimal("100.00"), "CNY"
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> transferService.transfer(
                        initiatorSub,
                        UUID.randomUUID().toString(),
                        request
                )
        );

        assertEquals(422, exception.getStatusCode().value());
        assertEquals(new BigDecimal("50.00"), balanceOf(fromId));
        assertEquals(new BigDecimal("500.00"), balanceOf(toId));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    //Propagation.NOT_SUPPORTED 表示：这个方法在没有事务的环境中执行；如果调用方已经有事务，就先挂起调用方事务，等方法结束后再恢复。
    void rollsBackTransferRecordWhenBalanceIsInsufficient() {
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();
        String initiatorSub = "test-initiator";
        String idempotencyKey = UUID.randomUUID().toString();

        try {
            createAccount(fromId, initiatorSub, "50.00");
            createAccount(toId, "test-recipient", "500.00");

            TransferRequest request = new TransferRequest(
                    fromId, toId, new BigDecimal("100.00"), "CNY"
            );

            ResponseStatusException exception = assertThrows(
                    ResponseStatusException.class,
                    () -> transferService.transfer(
                            initiatorSub, idempotencyKey, request
                    )
            );

            assertEquals(422, exception.getStatusCode().value());

            Long recordCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM transfer_record
                WHERE initiator_sub = ?
                  AND idempotency_key = ?
                """,
                    Long.class,
                    initiatorSub,
                    idempotencyKey
            );

            assertEquals(0L, recordCount.longValue());
            assertEquals(new BigDecimal("50.00"), balanceOf(fromId));
            assertEquals(new BigDecimal("500.00"), balanceOf(toId));
        } finally {
            // 本测试没有外层事务，需要主动清理已提交的测试数据。
            // 先删转账记录，再删账户，避免外键约束阻止清理。
            jdbcTemplate.update("""
        DELETE FROM outbox_event
        WHERE transfer_id IN (
            SELECT id
            FROM transfer_record
            WHERE initiator_sub = ?
              AND idempotency_key = ?
        )
        """,
                    initiatorSub,
                    idempotencyKey
            );

            jdbcTemplate.update("""
                DELETE FROM transfer_record
                WHERE initiator_sub = ?
                  AND idempotency_key = ?
                """,
                    initiatorSub,
                    idempotencyKey
            );

            jdbcTemplate.update(
                    "DELETE FROM account WHERE id IN (?, ?)",
                    fromId,
                    toId
            );
        }
    }

    @Test
    void rejectsChangedRequestWithSameIdempotencyKey() {
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();
        String initiatorSub = "test-initiator";
        String idempotencyKey = UUID.randomUUID().toString();

        createAccount(fromId, initiatorSub, "1000.00");
        createAccount(toId, "test-recipient", "500.00");

        TransferRequest firstRequest = new TransferRequest(
                fromId, toId, new BigDecimal("100.00"), "CNY"
        );

        transferService.transfer(
                initiatorSub, idempotencyKey, firstRequest
        );

        TransferRequest changedRequest = new TransferRequest(
                fromId, toId, new BigDecimal("200.00"), "CNY"
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> transferService.transfer(
                        initiatorSub, idempotencyKey, changedRequest
                )
        );

        assertEquals(409, exception.getStatusCode().value());

        assertEquals(new BigDecimal("900.00"), balanceOf(fromId));
        assertEquals(new BigDecimal("600.00"), balanceOf(toId));

        Long recordCount = jdbcTemplate.queryForObject("""
            SELECT COUNT(*)
            FROM transfer_record
            WHERE initiator_sub = ?
              AND idempotency_key = ?
            """,
                Long.class,
                initiatorSub,
                idempotencyKey
        );

        assertEquals(1L, recordCount.longValue());
    }

    @Test
    void rejectsTransferFromAnotherUsersAccount() {
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();
        String idempotencyKey = UUID.randomUUID().toString();

        createAccount(fromId, "account-owner", "1000.00");
        createAccount(toId, "test-recipient", "500.00");

        TransferRequest request = new TransferRequest(
                fromId, toId, new BigDecimal("100.00"), "CNY"
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> transferService.transfer(
                        "another-user", idempotencyKey, request
                )
        );

        assertEquals(403, exception.getStatusCode().value());
        assertEquals(new BigDecimal("1000.00"), balanceOf(fromId));
        assertEquals(new BigDecimal("500.00"), balanceOf(toId));

        Long recordCount = jdbcTemplate.queryForObject("""
            SELECT COUNT(*)
            FROM transfer_record
            WHERE initiator_sub = ?
              AND idempotency_key = ?
            """,
                Long.class,
                "another-user",
                idempotencyKey
        );

        assertEquals(0L, recordCount.longValue());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void rollsBackEverythingWhenOutboxOperationFails() {
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();
        String initiatorSub = "test-initiator";
        String idempotencyKey = UUID.randomUUID().toString();

        AtomicReference<UUID> transferId = new AtomicReference<>();

        try {
            createAccount(fromId, initiatorSub, "1000.00");
            createAccount(toId, "test-recipient", "500.00");

            doAnswer(invocation -> {
                StoredTransfer stored = invocation.getArgument(0);
                transferId.set(stored.id());

                // 先真实写入事件，再模拟事务结束前的失败。
                invocation.callRealMethod();

                throw new IllegalStateException("Simulated outbox failure");
            }).when(outboxRepository)
                    .insertTransferCompleted(any(StoredTransfer.class), anyString());

            TransferRequest request = new TransferRequest(
                    fromId, toId, new BigDecimal("100.00"), "CNY"
            );

            IllegalStateException exception = assertThrows(
                    IllegalStateException.class,
                    () -> transferService.transfer(
                            initiatorSub, idempotencyKey, request
                    )
            );

            assertEquals("Simulated outbox failure", exception.getMessage());
            assertNotNull(transferId.get());

            assertEquals(new BigDecimal("1000.00"), balanceOf(fromId));
            assertEquals(new BigDecimal("500.00"), balanceOf(toId));

            Long transferCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM transfer_record WHERE id = ?",
                    Long.class,
                    transferId.get()
            );

            Long eventCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM outbox_event WHERE transfer_id = ?",
                    Long.class,
                    transferId.get()
            );

            assertEquals(0L, transferCount.longValue());
            assertEquals(0L, eventCount.longValue());
        } finally {
            jdbcTemplate.update("""
                DELETE FROM outbox_event
                WHERE transfer_id IN (
                    SELECT id FROM transfer_record
                    WHERE initiator_sub = ?
                      AND idempotency_key = ?
                )
                """,
                    initiatorSub, idempotencyKey
            );

            jdbcTemplate.update("""
                DELETE FROM transfer_record
                WHERE initiator_sub = ?
                  AND idempotency_key = ?
                """,
                    initiatorSub, idempotencyKey
            );

            jdbcTemplate.update(
                    "DELETE FROM account WHERE id IN (?, ?)",
                    fromId, toId
            );
        }
    }
}
