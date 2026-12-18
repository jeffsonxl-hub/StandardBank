package com.example.banking.transfer.reservation;

import java.util.UUID;

public record FundsCommandResult(
        UUID commandId,
        UUID sagaId,
        String eventType,
        String payload
) {
}
