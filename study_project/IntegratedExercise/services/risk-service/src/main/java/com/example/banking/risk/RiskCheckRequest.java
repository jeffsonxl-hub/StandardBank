package com.example.banking.risk;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.util.UUID;

public record RiskCheckRequest(
        @NotNull
        UUID toAccountId,

        @NotNull
        @DecimalMin("0.01")
        @Digits(integer = 16, fraction = 2)
        BigDecimal amount,

        @NotNull
        @Pattern(regexp = "CNY")
        String currency
) {
}
