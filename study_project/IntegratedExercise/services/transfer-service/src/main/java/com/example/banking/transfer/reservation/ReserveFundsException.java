package com.example.banking.transfer.reservation;

import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ResponseStatusException;

public class ReserveFundsException extends ResponseStatusException {
    public ReserveFundsException(String reason) {
        super(HttpStatusCode.valueOf(422), reason);
    }
}
