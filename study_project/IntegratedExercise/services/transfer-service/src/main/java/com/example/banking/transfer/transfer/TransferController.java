package com.example.banking.transfer.transfer;


import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/transfers")
@Profile("local")
public class TransferController {
    private static final String LOCAL_ALICE_SUB =
            "11111111-1111-1111-1111-111111111111";
    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    public ResponseEntity<TransferResponse> transfer(
            @RequestHeader("Idemotency-Key") String idemotencyKey,
            @Valid @RequestBody TransferRequest transferRequest
    ){
        if (idemotencyKey.isBlank() || idemotencyKey.length() > 64) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key must contain 1 to 64 characters");
        }
        TransferResult result = transferService.transfer(
                LOCAL_ALICE_SUB,
                idemotencyKey,
                transferRequest
        );

        HttpStatus status = result.created()? HttpStatus.CREATED:HttpStatus.OK;

        return ResponseEntity.status(status).body(result.response());
    }
}
