package com.example.banking.deposit.saga;

import com.example.banking.deposit.outbox.OutboxRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class DepositSagaService {

    private final DepositSagaRepository depositSagaRepository;
    private final OutboxRepository outboxRepository;

    public DepositSagaService(DepositSagaRepository depositSagaRepository,OutboxRepository outboxRepository) {
        this.depositSagaRepository = depositSagaRepository;
        this.outboxRepository = outboxRepository;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DepositSaga startDeposit(
            String initiatorSub,
            String idempotencyKey,
            UUID sourceAccountId,
            BigDecimal amount
    ) {
        var saga = new DepositSaga(
                UUID.randomUUID(),
                initiatorSub,
                idempotencyKey,
                sourceAccountId,
                amount,
                "CNY",
                12,
                "RESERVING_FUNDS",
                null
        );

        if (depositSagaRepository.insertIfAbsent(saga)){
            //save reserve event to outbox
            outboxRepository.insertReserveFunds(saga);
            return saga;
        }


        var existing = depositSagaRepository.findByRequestKey(
                initiatorSub, idempotencyKey
        ).orElseThrow(() -> new IllegalStateException("Existing Saga not found"));

        if (!existing.sourceAccountId().equals(sourceAccountId)
                || existing.amount().compareTo(amount) != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Request key was used for another deposit.");
        }

        return existing;
    }

    public DepositSaga getDeposit(UUID id, String initiatorSub) {
        return depositSagaRepository.findById(id)
                .filter(saga -> saga.initiatorSub().equals(initiatorSub))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Deposit request not found"
                ));
    }
}
