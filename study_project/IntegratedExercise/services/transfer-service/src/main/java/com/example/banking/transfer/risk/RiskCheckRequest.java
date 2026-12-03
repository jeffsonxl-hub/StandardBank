package com.example.banking.transfer.risk;

import java.math.BigDecimal;

public record RiskCheckRequest(
        BigDecimal amount,
        String currency
) {
}
