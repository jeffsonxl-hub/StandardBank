package com.example.banking.deposit.messaging;

import com.example.banking.deposit.saga.DepositSagaService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import com.example.banking.deposit.saga.DepositSagaRepository;

import java.util.UUID;

@Component
@Profile("local")
public class CaptureAndReleaseFundsResultListener {

    private final ObjectMapper mapper;
    private final DepositSagaService sagaService;
    private final DepositSagaRepository sagaRepository;

    public CaptureAndReleaseFundsResultListener(ObjectMapper mapper, DepositSagaService sagaService, DepositSagaRepository sagaRepository) {
        this.mapper = mapper;
        this.sagaService = sagaService;
        this.sagaRepository = sagaRepository;
    }

    @RabbitListener(queues = "deposit.funds.capture.results")
    public void onMessage(Message message) {
        var reply = mapper.readValue(message.getBody(), FundsReply.class);
        if (!"funds.captured.v1".equals(reply.eventType())) {
            throw new AmqpRejectAndDontRequeueException("Unexpected capture reply type");
        }

        sagaService.completeAfterCapture(reply.sagaId(), reply.commandId());
    }

    @RabbitListener(queues = "deposit.funds.release.results")
    public void onReleaseMessage(Message message) {
        var reply = mapper.readValue(message.getBody(), FundsReply.class);
        if (!"funds.released.v1".equals(reply.eventType())) {
            throw new AmqpRejectAndDontRequeueException("Unexpected release reply type");
        }

        sagaRepository.markFailedAfterRelease(reply.sagaId(), reply.commandId());
    }

    public record FundsReply(UUID sagaId, UUID commandId, String eventType) {}
}