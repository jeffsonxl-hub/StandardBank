package com.example.banking.transfer.messaging;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@Profile("local")
@EnableScheduling
public class RabbitTopologyConfig {

    public static final String EXCHANGE = "banking.events";
    public static final String TRANSFER_COMPLETED = "transfer.completed.v1";
    public static final String NOTIFICATION_QUEUE = "notification.transfer.completed.v1";

    @Bean
    public DirectExchange bankingEventsExhange(){
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue transferNotificationsQueue(){
        return QueueBuilder.durable(NOTIFICATION_QUEUE)
                .quorum()
                .build();
    }

    @Bean
    public Binding transferCompletedBinding(Queue transferNotificationsQueue, DirectExchange bankingEventsExchange){
        return BindingBuilder
                .bind(transferNotificationsQueue)   //target queue
                .to(bankingEventsExchange)          //exchange
                .with(TRANSFER_COMPLETED);          //routing key
    }

}
