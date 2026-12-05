package com.example.banking.notification.message;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferCompletedEvent(
        @NotNull
        UUID eventId,

        @NotNull
        @Pattern(regexp = "transfer[.]completed[.]v1")
        String eventType,

        @NotNull
        UUID transferId,

        @NotBlank
        @Size(max = 255)
        String recipientSub,

        @NotNull
        @DecimalMin("0.01")
        @Digits(integer = 16, fraction = 2)
        BigDecimal amount,

        @NotNull
        @Pattern(regexp = "CNY")
        String currency,

        @NotNull
        Instant occurredAt
) {
}
