package com.kuiliu.springdemo.hotcachelab.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@MapperScan("com.kuiliu.springdemo.hotcachelab.mapper")
public class CacheLabMyBatisConfig {
}
