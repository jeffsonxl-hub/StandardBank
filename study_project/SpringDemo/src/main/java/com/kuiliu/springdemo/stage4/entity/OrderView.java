package com.kuiliu.springdemo.stage4.entity;

import lombok.Data;

@Data
public class OrderView {

    private Long id;
    private Integer quantity;
    private Product product;
}
