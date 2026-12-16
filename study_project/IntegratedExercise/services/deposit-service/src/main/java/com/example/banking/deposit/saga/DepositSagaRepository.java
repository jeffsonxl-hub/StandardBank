package com.example.banking.deposit.saga;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class DepositSagaRepository {
    private final JdbcTemplate jdbcTemplate;

    private static final RowMapper<DepositSaga> ROW_MAPPER =
            (rs, rowNum) -> new DepositSaga(
                    rs.getObject("id", UUID.class),
                    rs.getString("initiator_sub"),
                    rs.getString("idempotency_key"),
                    rs.getObject("source_account_id", UUID.class),
                    rs.getBigDecimal("amount"),
                    rs.getString("currency"),
                    rs.getInt("term_months"),
                    rs.getString("status"),
                    rs.getString("failure_reason")
            );
    public DepositSagaRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean insertIfAbsent(DepositSaga saga) {
        String sql = """
                INSERT INTO deposit_saga (
                    id, initiator_sub, idempotency_key,
                    source_account_id, amount, currency,
                    term_months, status, failure_reason
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (initiator_sub, idempotency_key)
                DO NOTHING
                """;

        return jdbcTemplate.update(
                sql,
                saga.id(),
                saga.initiatorSub(),
                saga.idempotencyKey(),
                saga.sourceAccountId(),
                saga.amount(),
                saga.currency(),
                saga.termMonths(),
                saga.status(),
                saga.failureReason()
        ) == 1;
    }

    public Optional<DepositSaga> findById(UUID id) {
        String sql = """
                SELECT id, initiator_sub, idempotency_key,
                       source_account_id, amount, currency,
                       term_months, status, failure_reason
                FROM deposit_saga
                WHERE id = ?
                """;

        return jdbcTemplate.query(sql, ROW_MAPPER, id)
                .stream()
                .findFirst();
    }

    public Optional<DepositSaga> findByRequestKey(
            String initiatorSub,
            String idempotencyKey
    ) {
        String sql = """
            SELECT id, initiator_sub, idempotency_key,
                   source_account_id, amount, currency,
                   term_months, status, failure_reason
            FROM deposit_saga
            WHERE initiator_sub = ? AND idempotency_key = ?
            """;

        return jdbcTemplate.query(
                sql, ROW_MAPPER, initiatorSub, idempotencyKey
        ).stream().findFirst();
    }

    public void markPublished(UUID commandId) {
        String sql = """
            UPDATE outbox_event
            SET published_at = CURRENT_TIMESTAMP
            WHERE id = ?
              AND published_at IS NULL
            """;

        jdbcTemplate.update(sql, commandId);
    }
}
