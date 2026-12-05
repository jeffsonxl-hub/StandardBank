package com.example.banking.notification.notification;

import com.example.banking.notification.message.TransferCompletedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
public class NotificationRepositoryIntegrationTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    void saveOnlyOneNotificationForRepeatEvent(){
        TransferCompletedEvent event = new TransferCompletedEvent(
                UUID.randomUUID(),
                "transfer.completed.v1",
                UUID.randomUUID(),
                "test-recipient",
                new BigDecimal("10.00"),
                "CNY",
                Instant.parse("2026-12-05T02:30:00Z")
        );
        notificationRepository.insertIfAbsent(event);
        notificationRepository.insertIfAbsent(event);

        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM notification
                WHERE event_id = ?
                """,
                Long.class,
                event.eventId().toString()
        );
        assertEquals(1L, count.longValue());
        BigDecimal amount = jdbcTemplate.queryForObject("""
                SELECT amount
                FROM notification
                WHERE event_id = ?
                """,
                BigDecimal.class,
                event.eventId().toString()
        );

        assertEquals(new BigDecimal("10.00"), amount);
    }
}
