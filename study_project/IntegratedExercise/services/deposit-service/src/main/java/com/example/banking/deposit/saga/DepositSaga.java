package com.example.banking.deposit.saga;

import java.math.BigDecimal;
import java.util.UUID;

public record DepositSaga(
        UUID id,
        String initiatorSub,
        String idempotencyKey,
        UUID sourceAccountId,
        BigDecimal amount,
        String currency,
        int termMonths,
        String status,
        String failureReason
) {
}
