package com.example.banking.deposit.saga;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.example.banking.deposit.outbox.OutboxRepository;

@Component
@Profile("local")
public class DepositSagaWorker {

    private static final Logger log = LoggerFactory.getLogger(DepositSagaWorker.class);

    private final DepositSagaRepository sagaRepository;
    private final DepositSagaService sagaService;
    private final OutboxRepository outboxRepository;

    public DepositSagaWorker(
            DepositSagaRepository sagaRepository, DepositSagaService sagaService, OutboxRepository outboxRepository
    ) {
        this.sagaRepository = sagaRepository;
        this.sagaService = sagaService;
        this.outboxRepository = outboxRepository;
    }

    @Scheduled(initialDelay = 5000, fixedDelay = 5000)
    public void prepareCaptures() {
        for (var sagaId : sagaRepository.findCreatingDepositIds()) {
            try {
                sagaService.prepareCapture(sagaId);
            } catch (RuntimeException ex) {
                log.warn("Could not prepare capture for Saga {}", sagaId, ex);
            }
        }
    }


    @Scheduled(initialDelay = 10000, fixedDelay = 10000)
    public void retryTimedOutCommands() {
        int count = outboxRepository.requeueTimedOutCommands();
        if (count > 0) {
            log.info("Requeued {} command(s) waiting for Saga replies", count);
        }
    }
}