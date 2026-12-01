package com.kuiliu.springdemo.springTest;

import com.kuiliu.springdemo.springTest.ioc.Address;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

@Configuration
@ComponentScan("com.kuiliu.springdemo.springTest")
@EnableAspectJAutoProxy
public class AppConfig {

    @Bean("address")
    //customer the way to assemble the bean, like proviing different parameter value to create instance
    public Address address() {
        return new Address("Dalian","Shandong Road");
    }
}
