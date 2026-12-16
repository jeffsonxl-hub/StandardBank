package com.example.banking.transfer.reservation;

import java.math.BigDecimal;
import java.util.UUID;

public record FundsReservation(
        UUID sagaId,
        UUID accountId,
        String initiatorSub,
        BigDecimal amount,
        String currency,
        String status
) {
}
