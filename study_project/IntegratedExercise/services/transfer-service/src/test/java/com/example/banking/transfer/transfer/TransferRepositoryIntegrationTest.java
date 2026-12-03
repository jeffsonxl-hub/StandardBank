package com.example.banking.transfer.transfer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;


import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
public class TransferRepositoryIntegrationTest {

    @Autowired
    private TransferRepository transferRepository;

    @Test
    public void insertOnlyOnceForSameUserAndKey(){
        String initiatorSub =
                "11111111-1111-1111-1111-111111111111";
        String idempotencyKey = UUID.randomUUID().toString();
        UUID transferId = UUID.randomUUID();

        TransferRequest request = new TransferRequest(
                UUID.fromString(
                        "00000000-0000-0000-0000-000000000001"),
                UUID.fromString(
                        "00000000-0000-0000-0000-000000000002"),
                new BigDecimal("100.00"),
                "CNY"
        );

        var first = transferRepository.insertIfAbsent(
                transferId, initiatorSub, idempotencyKey, request
        );

        assertTrue(first.isPresent());
        assertEquals(transferId, first.orElseThrow().id());
        assertEquals(
                0,
                request.amount().compareTo(first.orElseThrow().amount())
        );

        var duplicate = transferRepository.insertIfAbsent(
                UUID.randomUUID(),
                initiatorSub,
                idempotencyKey,
                request
        );

        assertTrue(duplicate.isEmpty());

        var stored = transferRepository.findByIdempotencyKey(
                initiatorSub, idempotencyKey
        );

        assertTrue(stored.isPresent());
        assertEquals(transferId, stored.orElseThrow().id());
    }
}
