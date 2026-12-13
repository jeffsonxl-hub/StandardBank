package com.example.banking.notification.notification;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID eventId,
        UUID transferId,
        String amount,
        String currency,
        Instant occurredAt,
        Instant createdAt
) {
}
