package com.example.banking.deposit.saga;

import com.example.banking.deposit.outbox.OutboxRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class DepositSagaIntegrationTest {

    @Autowired
    private DepositSagaService depositSagaService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoSpyBean
    private OutboxRepository outboxRepository;

    @Test
    void rollsBackSagaAndCommandWhenOutboxOperationFails() {
        String initiatorSub = "rollback-test-" + UUID.randomUUID();
        String requestKey = UUID.randomUUID().toString();

        doAnswer(invocation -> {
            invocation.callRealMethod();
            throw new IllegalStateException("Simulated outbox failure");
        }).when(outboxRepository).insertReserveFunds(any(DepositSaga.class));

        try {
            assertThrows(
                    IllegalStateException.class,
                    () -> depositSagaService.startDeposit(
                            initiatorSub,
                            requestKey,
                            UUID.randomUUID(),
                            new BigDecimal("20.00")
                    )
            );

            Long sagaCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM deposit_saga WHERE initiator_sub = ?",
                    Long.class,
                    initiatorSub
            );

            Long commandCount = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*) FROM outbox_event
                    WHERE payload->>'initiatorSub' = ?
                    """,
                    Long.class,
                    initiatorSub
            );

            assertEquals(0L, sagaCount.longValue());
            assertEquals(0L, commandCount.longValue());
        } finally {
            jdbcTemplate.update(
                    """
                    DELETE FROM outbox_event
                    WHERE payload->>'initiatorSub' = ?
                    """,
                    initiatorSub
            );
            jdbcTemplate.update(
                    "DELETE FROM deposit_saga WHERE initiator_sub = ?",
                    initiatorSub
            );
        }
    }
}