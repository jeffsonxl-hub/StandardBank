package com.example.banking.transfer.account;
import java.util.UUID;
public record AccountResponse(
        UUID id,
        String displayName,
        String currency,
        String status
) {
}
