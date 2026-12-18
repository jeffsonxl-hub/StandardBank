package com.example.banking.transfer.messaging;

import com.example.banking.transfer.reservation.FundsCommandResult;
import com.example.banking.transfer.reservation.FundsCommandResultRepository;
import com.example.banking.transfer.reservation.FundsReservationService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

@Component
@Profile("local")
public class CaptureAndReleaseFundsListener {

    private final ObjectMapper mapper;
    private final FundsReservationService reservationService;
    private final FundsCommandResultRepository resultRepository;

    public CaptureAndReleaseFundsListener(
            ObjectMapper mapper,
            FundsReservationService reservationService,
            FundsCommandResultRepository resultRepository
    ) {
        this.mapper = mapper;
        this.reservationService = reservationService;
        this.resultRepository = resultRepository;
    }

    @Transactional
    @RabbitListener(queues = {"transfer.funds.capture.v1","transfer.funds.release.v1"})
    public void onMessage(Message message) {
        var command = mapper.readValue(message.getBody(), FundsCommand.class);
        boolean release = switch (command.eventType()) {
            case "funds.release.v1" -> true;
            case "funds.capture.v1" -> false;
            default -> throw new AmqpRejectAndDontRequeueException("Unexpected funds command");
        };


        String eventType = release? "funds.released.v1":"funds.captured.v1";

        var saved = resultRepository.findByCommandId(command.commandId());
        if (saved.isPresent()) {
            var result = saved.get();
            if (!result.sagaId().equals(command.sagaId())
                    || !eventType.equals(result.eventType())) {
                throw new AmqpRejectAndDontRequeueException("Capture command ID conflict");
            }
            resultRepository.markPendingForReplay(command.commandId());
            return;
        }
        if (release) {
            reservationService.releaseFunds(
                    command.sagaId(), command.accountId(), command.initiatorSub()
            );
        }else{
            reservationService.captureFunds(
                    command.sagaId(), command.accountId(), command.initiatorSub()
            );
        }


        String payload = mapper.writeValueAsString(Map.of(
                "eventType", eventType,
                "commandId", command.commandId(),
                "sagaId", command.sagaId()
        ));

        resultRepository.insert(new FundsCommandResult(
                command.commandId(), command.sagaId(), eventType, payload
        ));
    }

    public record FundsCommand(
            String eventType, UUID commandId, UUID sagaId,
            UUID accountId, String initiatorSub
    ) {}
}