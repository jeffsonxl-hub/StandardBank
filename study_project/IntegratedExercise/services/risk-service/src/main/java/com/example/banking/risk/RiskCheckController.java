package com.example.banking.risk;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/internal/risk")
public class RiskCheckController {

    private static final BigDecimal SINGLE_TRANSFER_LIMIT =
            new BigDecimal("5000.00");

    private static final Set<UUID> BLOCKED_ACCOUNTS = Set.of(
            UUID.fromString("00000000-0000-0000-0000-000000000999")
    );

    @PostMapping("/check")
    public RiskCheckResponse check(
            @Valid @RequestBody RiskCheckRequest request
    ) {
        if (BLOCKED_ACCOUNTS.contains(request.toAccountId()))
            return new RiskCheckResponse(false, "RECIPIENT_BLOCKED");

        if (request.amount().compareTo(SINGLE_TRANSFER_LIMIT) > 0) {
            return new RiskCheckResponse(
                    false, "SINGLE_TRANSFER_LIMIT_EXCEEDED"
            );
        }

        return new RiskCheckResponse(true, "APPROVED");
    }
}
