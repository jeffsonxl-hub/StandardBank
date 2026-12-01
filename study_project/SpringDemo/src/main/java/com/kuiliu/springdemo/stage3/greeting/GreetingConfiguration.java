package com.kuiliu.springdemo.stage3.greeting;


import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class GreetingConfiguration {

    @Bean
    @ConditionalOnProperty(prefix = "study",name = "greeting-mode", havingValue = "formal")
    public GreetingService formalGreetingService() {
        return () -> "Good Morning";
    }

    @Bean
    @ConditionalOnProperty(prefix = "study",name = "greeting-mode", havingValue = "casual",matchIfMissing = true)
    public GreetingService casualGreetingService() {
        return () -> "Hi there";
    }

}
