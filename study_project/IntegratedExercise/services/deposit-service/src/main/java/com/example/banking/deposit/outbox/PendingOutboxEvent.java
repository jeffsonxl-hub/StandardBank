package com.example.banking.deposit.outbox;

import java.util.UUID;

public record PendingOutboxEvent(
        UUID id,
        String eventType,
        String payload
) {
}
