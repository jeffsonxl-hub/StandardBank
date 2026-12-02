package com.example.banking.transfer.transfer;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StoredTransfer(
        UUID id,
        UUID fromAccountId,
        UUID toAccountId,
        BigDecimal amount,
        String currency,
        Instant createdAt
) {
}
