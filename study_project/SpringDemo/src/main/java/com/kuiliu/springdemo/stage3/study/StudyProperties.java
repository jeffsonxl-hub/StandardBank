package com.kuiliu.springdemo.stage3.study;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "study")
public record StudyProperties(String shopName,int maxPageSize) {

}
