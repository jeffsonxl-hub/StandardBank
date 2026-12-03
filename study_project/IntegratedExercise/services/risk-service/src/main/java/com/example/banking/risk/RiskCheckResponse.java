package com.example.banking.risk;

public record RiskCheckResponse(
        boolean allowed,
        String reasonCode
) {
}
