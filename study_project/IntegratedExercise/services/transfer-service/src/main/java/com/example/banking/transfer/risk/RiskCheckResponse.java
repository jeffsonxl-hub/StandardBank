package com.example.banking.transfer.risk;

public record RiskCheckResponse(
        Boolean allowed,
        String reasonCode
) {
}
