package com.example.banking.risk;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/internal/risk")
public class RiskCheckController {

    private static final BigDecimal SINGLE_TRANSFER_LIMIT =
            new BigDecimal("5000.00");

    @PostMapping("/check")
    public RiskCheckResponse check(
            @Valid @RequestBody RiskCheckRequest request
    ) {
        if (request.amount().compareTo(SINGLE_TRANSFER_LIMIT) > 0) {
            return new RiskCheckResponse(
                    false, "SINGLE_TRANSFER_LIMIT_EXCEEDED"
            );
        }

        return new RiskCheckResponse(true, "APPROVED");
    }
}
