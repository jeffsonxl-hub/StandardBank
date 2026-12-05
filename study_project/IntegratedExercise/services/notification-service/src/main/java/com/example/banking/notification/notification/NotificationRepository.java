package com.example.banking.notification.notification;

import com.example.banking.notification.message.TransferCompletedEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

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
}
