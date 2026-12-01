package com.kuiliu.springdemo.entity;

import lombok.Data;

@Data
public class Course {
    private Long id;
    private String name;
    private Department department;
}
