package com.example.banking.transfer.outbox;

import java.util.UUID;

public record PendingOutboxEvent(
        UUID id,
        String eventType,
        String payload
) {
}
