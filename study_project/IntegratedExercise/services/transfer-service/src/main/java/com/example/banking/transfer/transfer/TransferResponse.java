package com.example.banking.transfer.transfer;

import java.time.Instant;
import java.util.UUID;

public record TransferResponse(
        UUID transferId,
        String status,
        String amount,
        String currency,
        Instant createdAt
) {
}