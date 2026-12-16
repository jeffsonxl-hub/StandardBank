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

}
