package com.example.banking.notification.message;
import com.example.banking.notification.notification.NotificationService;
import jakarta.validation.Validator;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@Profile("local")
public class TransferCompletedListener {
    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final NotificationService notificationService;

    public TransferCompletedListener(ObjectMapper objectMapper, Validator validator, NotificationService notificationService) {
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.notificationService = notificationService;
    }


    @RabbitListener(queues = "notification.transfer.completed.v1")
    public void onMessage(Message message) throws AmqpRejectAndDontRequeueException {
        TransferCompletedEvent event;
        try{
            event = objectMapper.readValue(message.getBody(), TransferCompletedEvent.class);
        }catch(JacksonException e){
            throw new AmqpRejectAndDontRequeueException("Invalid message body", e);
        }

        if (event == null || !validator.validate(event).isEmpty()) {
            throw new AmqpRejectAndDontRequeueException(
                    "Transfer event violates the message contract"
            );
        }
        notificationService.handleTransferCompleted(event);
    }
}
