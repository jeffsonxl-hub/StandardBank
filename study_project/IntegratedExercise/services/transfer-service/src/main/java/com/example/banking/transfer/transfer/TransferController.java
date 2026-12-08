package com.example.banking.transfer.transfer;


import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {
    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    public ResponseEntity<TransferResponse> transfer(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody TransferRequest transferRequest
    ){
        if (idempotencyKey.isBlank() || idempotencyKey.length() > 64) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key must contain 1 to 64 characters");
        }
        TransferResult result = transferService.transfer(
                jwt.getSubject(),
                idempotencyKey,
                transferRequest
        );

        HttpStatus status = result.created()? HttpStatus.CREATED:HttpStatus.OK;

        return ResponseEntity.status(status).body(result.response());
    }
}
