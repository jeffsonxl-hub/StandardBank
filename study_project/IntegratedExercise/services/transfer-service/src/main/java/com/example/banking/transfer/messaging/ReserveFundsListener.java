package com.example.banking.transfer.messaging;

import com.example.banking.transfer.reservation.ReserveFundsCommandService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.UUID;

@Component
@Profile("local")
public class ReserveFundsListener {

    private final ObjectMapper mapper;
    private final ReserveFundsCommandService commandService;

    public ReserveFundsListener(
            ObjectMapper mapper,
            ReserveFundsCommandService commandService
    ) {
        this.mapper = mapper;
        this.commandService = commandService;
    }

    @RabbitListener(queues = "transfer.funds.reserve.v1")
    public void onMessage(Message message) {
        var command = mapper.readValue(message.getBody(), ReserveFundsCommand.class);
        commandService.handle(
                command.commandId(), command.sagaId(), command.accountId(),
                command.initiatorSub(), command.amount(), command.currency()
        );
    }

    public record ReserveFundsCommand(
            String eventType,
            UUID commandId,
            UUID sagaId,
            UUID accountId,
            String initiatorSub,
            BigDecimal amount,
            String currency
    ) {}
}