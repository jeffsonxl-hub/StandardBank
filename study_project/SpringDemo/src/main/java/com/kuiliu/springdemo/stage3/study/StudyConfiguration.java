package com.kuiliu.springdemo.stage3.study;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(StudyProperties.class)
public class StudyConfiguration {

}
