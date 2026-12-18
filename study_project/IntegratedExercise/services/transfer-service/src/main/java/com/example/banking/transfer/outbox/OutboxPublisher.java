package com.example.banking.transfer.outbox;
import com.example.banking.transfer.messaging.RabbitTopologyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
@Profile("local")
public class OutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private final RabbitTemplate rabbitTemplate;
    private final OutboxRepository outboxRepository;

    public OutboxPublisher(RabbitTemplate rabbitTemplate, OutboxRepository outboxRepository) {
        this.rabbitTemplate = rabbitTemplate;
        this.outboxRepository = outboxRepository;
    }

    @Scheduled(initialDelay = 5000, fixedDelay = 5000)
    public void publishPending() {
        List<PendingOutboxEvent> pendingOutboxEvents = outboxRepository.findPendingOutboxEvents();
        for (PendingOutboxEvent event : pendingOutboxEvents) {
            if (!sendAndConfirm(event)) {
                return;
            }
            outboxRepository.markPublished(event.id());
        }
    }

    @Scheduled(initialDelay = 5000, fixedDelay = 5000)
    public void publishFundsResults() {
        for (var result : outboxRepository.findPendingFundsResults()) {
            if (!sendAndConfirm(result)) {
                return;
            }
            outboxRepository.markFundsResultPublished(result.id());
        }
    }


    private boolean sendAndConfirm(PendingOutboxEvent event) {
        try {
            var message = MessageBuilder.withBody(event.payload().getBytes(StandardCharsets.UTF_8))
                    .setContentType("application/json")
                    .setContentEncoding(StandardCharsets.UTF_8.name())
                    .setMessageId(event.id().toString())
                    .setType(event.eventType())
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                    .build();

            // 每次发送尝试使用独立的确认关联对象。
            var correlation = new CorrelationData();

            rabbitTemplate.send(
                    RabbitTopologyConfig.EXCHANGE,  //exchange name
                    event.eventType(),              //routing key
                    message,                        //sending message
                    correlation                     //本次发布的关联信息
            );

            var confirm = correlation.getFuture()
                    .get(5, TimeUnit.SECONDS);
            if (!confirm.ack() || correlation.getReturned() != null) {
                log.warn("RabbitMQ rejected or returned message {}",event.id());
                return false;
            }
            return true;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception ex) {
            log.warn("Outbox event {} was not marked published; will retry later",
                    event.id(), ex);
            // 本批停止，避免连接故障时连续发送整批消息。
            return false;
        }
    }
}