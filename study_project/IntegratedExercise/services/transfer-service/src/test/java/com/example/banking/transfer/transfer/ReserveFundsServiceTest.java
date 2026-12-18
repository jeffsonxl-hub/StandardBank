package com.example.banking.transfer.transfer;
import com.example.banking.transfer.reservation.FundsCommandResultRepository;
import com.example.banking.transfer.reservation.FundsReservationService;
import com.example.banking.transfer.reservation.ReserveFundsCommandService;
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Transactional
public class ReserveFundsServiceTest {
    @Autowired
    private TransferService transferService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private FundsReservationService fundsReservationService;


    @Autowired
    private ReserveFundsCommandService reserveFundsCommandService;

    @Autowired
    FundsCommandResultRepository fundsCommandResultRepository;

    @MockitoBean
    private RiskClient riskClient;

    @MockitoSpyBean
    private OutboxRepository outboxRepository;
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
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void replaysOriginalRejectionAfterBalanceIncreases() {
        UUID accountId = UUID.randomUUID();
        UUID sagaId = UUID.randomUUID();
        UUID commandId = UUID.randomUUID();
        String owner = "test-deposit-owner";
        BigDecimal amount = new BigDecimal("20.00");

        try {
            createAccount(accountId, owner, "10.00");

            reserveFundsCommandService.handle(
                    commandId, sagaId, accountId, owner, amount, "CNY"
            );

            var stored = fundsCommandResultRepository.findByCommandId(commandId)
                    .orElseThrow();
            assertEquals("funds.reserve.rejected.v1", stored.eventType());

            jdbcTemplate.update(
                    "UPDATE account SET balance = ? WHERE id = ?",
                    new BigDecimal("100.00"), accountId
            );

            var repeated = reserveFundsCommandService.handle(
                    commandId, sagaId, accountId, owner, amount, "CNY"
            );

            assertEquals(stored, repeated);
            Long holds = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM funds_reservation WHERE account_id = ?",
                    Long.class, accountId
            );
            assertEquals(0L, holds.longValue());
        } finally {
            jdbcTemplate.update("DELETE FROM funds_command_result WHERE command_id = ?", commandId);
            jdbcTemplate.update("DELETE FROM funds_reservation WHERE account_id = ?", accountId);
            jdbcTemplate.update("DELETE FROM account WHERE id = ?", accountId);
        }
    }
}
