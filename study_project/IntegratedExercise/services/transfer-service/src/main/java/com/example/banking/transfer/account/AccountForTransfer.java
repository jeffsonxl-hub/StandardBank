package com.example.banking.transfer.account;

import java.math.BigDecimal;
import java.util.UUID;

public record AccountForTransfer(
        UUID id,
        String ownerSub,
        String currency,
        BigDecimal balance,
        String status
) {
}
