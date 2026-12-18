package com.example.banking.transfer.outbox;
import com.example.banking.transfer.transfer.StoredTransfer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class OutboxRepository {
    private JdbcTemplate jdbcTemplate;

    public OutboxRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insertTransferCompleted(StoredTransfer storedTransfer,String recipientSub) {
        UUID eventId = UUID.randomUUID();
        String sql = """
                INSERT INTO outbox_event(
                    id, transfer_id,event_type,payload)
                VALUES (?,?,'transfer.completed.v1',
                jsonb_build_object(
                'eventId', CAST(? AS text),
                'eventType', 'transfer.completed.v1',
                'transferId', CAST(? AS text),
                'recipientSub', CAST(? AS text),
                'amount', CAST(? AS text),
                'currency', CAST(? AS text),
                'occurredAt', CAST(? AS text)
                )
                )
                """;
        this.jdbcTemplate.update(
                sql,eventId,storedTransfer.id(),eventId.toString(),
                storedTransfer.id().toString(),recipientSub,
                storedTransfer.amount().toPlainString(),
                storedTransfer.currency(),
                storedTransfer.createdAt().toString()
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
        return jdbcTemplate.query(sql,
                (rs,rowNum) -> new PendingOutboxEvent(
                        rs.getObject("id",UUID.class),
                        rs.getString("event_type"),
                        rs.getString("payload")
                ));
    }

    public void markPublished(UUID eventId){
        String sql = """
                UPDATE outbox_event 
                SET published_at = CURRENT_TIMESTAMP
                WHERE id = ? 
                AND published_at IS NULL
        """;
        jdbcTemplate.update(sql,eventId);
    }


    public List<PendingOutboxEvent> findPendingFundsResults() {
        return jdbcTemplate.query("""
            SELECT command_id, event_type, payload::text AS payload
            FROM funds_command_result
            WHERE published_at IS NULL
            ORDER BY created_at, command_id
            LIMIT 20
            """, (rs, rowNum) -> new PendingOutboxEvent(
                rs.getObject("command_id", UUID.class),
                rs.getString("event_type"),
                rs.getString("payload")
        ));
    }

    public void markFundsResultPublished(UUID commandId) {
        jdbcTemplate.update("""
            UPDATE funds_command_result
            SET published_at = CURRENT_TIMESTAMP
            WHERE command_id = ? AND published_at IS NULL
            """, commandId);
    }
}
