package com.example.banking.deposit.messaging;
import com.example.banking.deposit.saga.DepositSagaRepository;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Component
@Profile("local")
public class ReserveFundsResultListener {

    private final ObjectMapper objectMapper;
    private final DepositSagaRepository depositSagaRepository;

    public ReserveFundsResultListener(ObjectMapper objectMapper, DepositSagaRepository depositSagaRepository) {
        this.objectMapper = objectMapper;
        this.depositSagaRepository = depositSagaRepository;
    }

    @RabbitListener(queues = SagaRabbitTopologyConfig.FUNDS_RESULTS_QUEUE)
    public void onMessage(Message message){
        var reply = objectMapper.readValue(message.getBody(),ReserveReply.class);

        switch (reply.eventType()){
            case "funds.reserved.v1" ->depositSagaRepository.applyReserveResult(
                    reply.sagaId(),reply.commandId(),"CREATING_DEPOSIT", null
            );
            case "funds.reserve.rejected.v1" ->depositSagaRepository.applyReserveResult(
                    reply.sagaId(),reply.commandId(),"FAILED", reply.failureReason()
            );
            default -> throw new AmqpRejectAndDontRequeueException(
                    "Unexpected reserve reply type: " + reply.eventType()
            );
        }
    }

    public record ReserveReply(
            UUID sagaId, UUID commandId, String eventType, String failureReason
    ){}
}
