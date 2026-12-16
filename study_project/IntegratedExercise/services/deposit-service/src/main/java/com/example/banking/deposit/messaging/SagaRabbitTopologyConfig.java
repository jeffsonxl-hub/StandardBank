package com.example.banking.deposit.messaging;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class SagaRabbitTopologyConfig {

    public static final String COMMAND_EXCHANGE = "banking.commands";
    public static final String RESERVE_FUNDS = "funds.reserve.v1";
    public static final String RESERVE_FUNDS_QUEUE =
            "transfer.funds.reserve.v1";

    @Bean
    public DirectExchange bankingCommandsExchange(){
        return new DirectExchange(COMMAND_EXCHANGE,true,false);
    }

    @Bean
    public Queue reserveFundsQueue(){
        return QueueBuilder.durable(RESERVE_FUNDS_QUEUE).quorum().build();
    }

    @Bean
    public Binding reserveFundsBinding(
            Queue reserveFundsQueue,
            DirectExchange bankingCommandsExchange
    ){
        return BindingBuilder.bind(reserveFundsQueue).to(bankingCommandsExchange).with(RESERVE_FUNDS);
    }
}
