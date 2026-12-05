package com.example.banking.transfer.risk;

import java.math.BigDecimal;
import java.util.UUID;

public record RiskCheckRequest(
        UUID toAccountId,
        BigDecimal amount,
        String currency
) {
}
