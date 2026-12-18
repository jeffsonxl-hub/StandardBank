package com.example.banking.deposit.outbox;

import com.example.banking.deposit.saga.DepositSaga;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class OutboxRepository {

    private final JdbcTemplate jdbcTemplate;

    public OutboxRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insertReserveFunds(DepositSaga saga) {
        UUID commandId = UUID.randomUUID();

        String sql = """
                INSERT INTO outbox_event (
                    id, saga_id, event_type, payload
                )
                VALUES (?, ?, 'funds.reserve.v1',
                    jsonb_build_object(
                        'commandId', CAST(? AS text),
                        'eventType', 'funds.reserve.v1',
                        'sagaId', CAST(? AS text),
                        'accountId', CAST(? AS text),
                        'initiatorSub', CAST(? AS text),
                        'amount', CAST(? AS numeric),
                        'currency', CAST(? AS text)
                    )
                )
                """;

        jdbcTemplate.update(
                sql,
                commandId,
                saga.id(),
                commandId.toString(),
                saga.id().toString(),
                saga.sourceAccountId().toString(),
                saga.initiatorSub(),
                saga.amount(),
                saga.currency()
        );
    }


    public List<PendingOutboxEvent> findPendingOutboxEvents() {
        String sql = """
            SELECT id, event_type, payload::text AS payload
            FROM outbox_event
            WHERE published_at IS NULL
            ORDER BY created_at, id
            LIMIT 20
            """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new PendingOutboxEvent(
                        rs.getObject("id", UUID.class),
                        rs.getString("event_type"),
                        rs.getString("payload")
                )
        );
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


    public void insertCaptureFunds(DepositSaga saga) {
        insertFundsCommand(saga,"funds.capture.v1");
    }

    public void insertReleaseFunds(DepositSaga saga) {
        insertFundsCommand(saga,"funds.release.v1");
    }

    private void insertFundsCommand(DepositSaga saga, String eventType) {
        UUID commandId = UUID.randomUUID();

        jdbcTemplate.update("""
            INSERT INTO outbox_event (id, saga_id, event_type, payload)
            VALUES (?, ?, ?, jsonb_build_object(
                'commandId', CAST(? AS text),
                'sagaId', CAST(? AS text),
                'accountId', CAST(? AS text),
                'initiatorSub', CAST(? AS text),
                'eventType',  CAST(? AS text)
            ))
            """, commandId, saga.id(), eventType, commandId.toString(),
                saga.id().toString(), saga.sourceAccountId().toString(),
                saga.initiatorSub(),eventType);
    }


    public int requeueTimedOutCommands(){
        String sql = """
            UPDATE outbox_event AS o 
            SET published_at = NULL 
            FROM deposit_saga as s
            WHERE o.saga_id = s.id 
            AND o.published_at <= CURRENT_TIMESTAMP - INTERVAL '30 seconds' 
            AND (s.status, o.event_type) IN (
                ('RESERVING_FUNDS', 'funds.reserve.v1'),
                ('CAPTURING_FUNDS', 'funds.capture.v1'),
                ('RELEASING_FUNDS', 'funds.release.v1')
            )
        """;
        return jdbcTemplate.update(sql);
    }
}
