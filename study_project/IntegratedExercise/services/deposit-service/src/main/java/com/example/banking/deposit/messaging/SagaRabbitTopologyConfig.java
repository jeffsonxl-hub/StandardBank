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
    public static final String FUNDS_RESULTS_QUEUE = "deposit.funds.results";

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

    @Bean
    public Declarables fundsResultsRoute() {
        var exchange = new DirectExchange("banking.events", true, false);
        var queue = QueueBuilder.durable(FUNDS_RESULTS_QUEUE).quorum().build();
        var captureResults = QueueBuilder.durable("deposit.funds.capture.results")
                .quorum()
                .build();
        var releaseResults = QueueBuilder.durable("deposit.funds.release.results")
                .quorum().build();
        return new Declarables(
                exchange,
                queue,
                BindingBuilder.bind(queue).to(exchange).with("funds.reserved.v1"),
                BindingBuilder.bind(queue).to(exchange).with("funds.reserve.rejected.v1"),
                captureResults,
                BindingBuilder.bind(captureResults).to(exchange).with("funds.captured.v1"),
                releaseResults,
                BindingBuilder.bind(releaseResults).to(exchange).with("funds.released.v1")
        );
    }

    @Bean
    public Declarables captureFundsRoute(DirectExchange bankingCommandsExchange) {
        var queue = QueueBuilder.durable("transfer.funds.capture.v1")
                .quorum()
                .build();

        return new Declarables(
                queue,
                BindingBuilder.bind(queue)
                        .to(bankingCommandsExchange)
                        .with("funds.capture.v1")
        );
    }

    @Bean
    public Declarables releaseFundsRoute(DirectExchange bankingCommandsExchange) {
        var queue = QueueBuilder.durable("transfer.funds.release.v1").quorum().build();

        return new Declarables(
                queue,
                BindingBuilder.bind(queue).to(bankingCommandsExchange).with("funds.release.v1")
        );
    }

}
