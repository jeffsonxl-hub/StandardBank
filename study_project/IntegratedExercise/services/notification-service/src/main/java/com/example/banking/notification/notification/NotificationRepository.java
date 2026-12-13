package com.example.banking.notification.notification;

import com.example.banking.notification.message.TransferCompletedEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Repository
public class NotificationRepository {

    private JdbcTemplate jdbcTemplate;

    public NotificationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }
    public void insertIfAbsent(TransferCompletedEvent event) {
        String sql = """
                INSERT INTO notification(
                    event_id,
                    transfer_id,
                    recipient_sub,
                    amount,
                    currency,
                    occurred_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE event_id = event_id
                """;
        jdbcTemplate.update(
                sql,
                event.eventId().toString(),
                event.transferId().toString(),
                event.recipientSub(),
                event.amount(),
                event.currency(),
                LocalDateTime.ofInstant(
                        event.occurredAt(), ZoneOffset.UTC
                )
        );
    }

    public List<NotificationResponse> findByRecipientSub(String recipientSub, int limit, long offset) {
        String sql = """
                SELECT event_id, transfer_id, amount, currency,
                    occurred_at, created_at
                FROM notification
                WHERE recipient_sub = ?
                ORDER BY created_at DESC, event_id DESC
                LIMIT ? OFFSET ?
        """;
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new NotificationResponse(
                        UUID.fromString(rs.getString("event_id")),
                        UUID.fromString(rs.getString("transfer_id")),
                        rs.getBigDecimal("amount").toPlainString(),
                        rs.getString("currency"),
                        rs.getObject("occurred_at", LocalDateTime.class)
                                .toInstant(ZoneOffset.UTC),
                        rs.getObject("created_at", LocalDateTime.class)
                                .toInstant(ZoneOffset.UTC)
                ),
                recipientSub,
                limit,
                offset
        );
    }
}
