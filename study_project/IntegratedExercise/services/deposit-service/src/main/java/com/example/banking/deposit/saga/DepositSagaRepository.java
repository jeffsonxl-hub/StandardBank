package com.example.banking.deposit.saga;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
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


    public void applyReserveResult(
            UUID sagaId, UUID commandId, String status, String failureReason
    ) {
        jdbcTemplate.update("""
            UPDATE deposit_saga AS s
            SET status = ?, failure_reason = ?, updated_at = CURRENT_TIMESTAMP
            WHERE s.id = ?
              AND s.status = 'RESERVING_FUNDS'
              AND EXISTS (
                  SELECT 1 FROM outbox_event o
                  WHERE o.id = ?
                    AND o.saga_id = s.id
                    AND o.event_type = 'funds.reserve.v1'
              )
            """, status, failureReason, sagaId, commandId);
    }


    public boolean moveToCapturingFunds(UUID sagaId) {
        return jdbcTemplate.update("""
            UPDATE deposit_saga
            SET status = 'CAPTURING_FUNDS', updated_at = CURRENT_TIMESTAMP
            WHERE id = ? AND status = 'CREATING_DEPOSIT'
            """, sagaId) == 1;
    }

    public void insertPendingContract(DepositSaga saga) {
        jdbcTemplate.update("""
            INSERT INTO deposit_contract (
                saga_id, initiator_sub, amount, currency, term_months, status
            )
            VALUES (?, ?, ?, ?, ?, 'PENDING')
            """, saga.id(), saga.initiatorSub(), saga.amount(),
                saga.currency(), saga.termMonths());
    }


    public List<UUID> findCreatingDepositIds() {
        return jdbcTemplate.query("""
            SELECT id FROM deposit_saga
            WHERE status = 'CREATING_DEPOSIT'
            ORDER BY updated_at, id
            LIMIT 20
            """, (rs, rowNum) -> rs.getObject("id", UUID.class));
    }


    public boolean markCompletedAfterCapture(UUID sagaId, UUID commandId) {
        return jdbcTemplate.update("""
            UPDATE deposit_saga AS s
            SET status = 'COMPLETED', updated_at = CURRENT_TIMESTAMP
            WHERE s.id = ?
              AND s.status = 'CAPTURING_FUNDS'
              AND EXISTS (
                  SELECT 1 FROM outbox_event o
                  WHERE o.id = ?
                    AND o.saga_id = s.id
                    AND o.event_type = 'funds.capture.v1'
              )
            """, sagaId, commandId) == 1;
    }

    public boolean activatePendingContract(UUID sagaId) {
        return jdbcTemplate.update("""
            UPDATE deposit_contract
            SET status = 'ACTIVE', activated_at = CURRENT_TIMESTAMP
            WHERE saga_id = ? AND status = 'PENDING'
            """, sagaId) == 1;
    }


    public boolean moveToReleasingFunds(UUID sagaId, String reason) {
        return jdbcTemplate.update("""
            UPDATE deposit_saga
            SET status = 'RELEASING_FUNDS', failure_reason = ?,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = ? AND status = 'CREATING_DEPOSIT'
            """, reason, sagaId) == 1;
    }

    public void cancelPendingContract(UUID sagaId) {
        jdbcTemplate.update("""
            UPDATE deposit_contract
            SET status = 'CANCELLED'
            WHERE saga_id = ? AND status = 'PENDING'
            """, sagaId);
    }

    public void markFailedAfterRelease(UUID sagaId, UUID commandId) {
        jdbcTemplate.update("""
            UPDATE deposit_saga AS s
            SET status = 'FAILED', updated_at = CURRENT_TIMESTAMP
            WHERE s.id = ?
              AND s.status = 'RELEASING_FUNDS'
              AND EXISTS (
                  SELECT 1 FROM outbox_event o
                  WHERE o.id = ?
                    AND o.saga_id = s.id
                    AND o.event_type = 'funds.release.v1'
              )
              AND NOT EXISTS (
                  SELECT 1 FROM deposit_contract c
                  WHERE c.saga_id = s.id AND c.status <> 'CANCELLED'
              )
            """, sagaId, commandId);
    }
}
