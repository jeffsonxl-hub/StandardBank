package com.example.banking.transfer.transfer;

public record TransferResult(
        TransferResponse response,
        boolean created
) {
}
