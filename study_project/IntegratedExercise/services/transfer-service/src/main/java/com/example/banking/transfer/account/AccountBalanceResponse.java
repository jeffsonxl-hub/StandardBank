package com.example.banking.transfer.account;

import java.util.UUID;

public record AccountBalanceResponse(
        UUID accountId,
        String balance,
        String currency
) {
}
