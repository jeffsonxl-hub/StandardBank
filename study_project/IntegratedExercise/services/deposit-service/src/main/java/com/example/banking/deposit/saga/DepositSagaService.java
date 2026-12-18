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

    @Transactional
    public void prepareCapture(UUID sagaId){
        if (!depositSagaRepository.moveToCapturingFunds(sagaId)){
            return;
        }
        var saga = depositSagaRepository.findById(sagaId).orElseThrow();
        depositSagaRepository.insertPendingContract(saga);
        outboxRepository.insertCaptureFunds(saga);
    }


    @Transactional
    public void completeAfterCapture(UUID sagaId, UUID commandId) {
        if (!depositSagaRepository.markCompletedAfterCapture(sagaId, commandId)) {
            return;
        }

        if (!depositSagaRepository.activatePendingContract(sagaId)) {
            throw new IllegalStateException("Pending contract missing for Saga " + sagaId);
        }
    }

    @Transactional
    public void prepareRelease(UUID sagaId, String reason) {
        if (!depositSagaRepository.moveToReleasingFunds(sagaId, reason)) {
            return;
        }

        var saga = depositSagaRepository.findById(sagaId).orElseThrow();
        depositSagaRepository.cancelPendingContract(sagaId);
        outboxRepository.insertReleaseFunds(saga);
    }
}
