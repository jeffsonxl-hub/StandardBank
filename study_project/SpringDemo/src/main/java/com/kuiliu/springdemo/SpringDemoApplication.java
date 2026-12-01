package com.kuiliu.springdemo;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan({"com.kuiliu.springdemo.mapper","com.kuiliu.springdemo.stage4.mapper"}) //扫描的是 Java 接口。MyBatis-Spring 会为这些接口创建代理对象，注册到 Spring 容器，让 Service 可以注入它们
public class SpringDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpringDemoApplication.class, args);
    }

}
