package com.example.banking.deposit.saga;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/deposits")
public class DepositController {

    private final DepositSagaService depositSagaService;

    public DepositController(DepositSagaService depositSagaService) {
        this.depositSagaService = depositSagaService;
    }

    @PostMapping
    public ResponseEntity<DepositSaga> startDeposit(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody DepositRequest request
    ){
        if (idempotencyKey.isBlank() || idempotencyKey.length() > 64) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must contain 1 to 64 characters"
            );
        }
        var sega = depositSagaService.startDeposit(
                jwt.getSubject(),
                idempotencyKey,
                request.sourceAccountId(),
                request.amount()
        );

        return ResponseEntity.accepted().body(sega);
    }

    @GetMapping("/{id}")
    public DepositSaga getDeposit(
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Jwt jwt
    ){
        return depositSagaService.getDeposit(id,jwt.getSubject());
    }
}
