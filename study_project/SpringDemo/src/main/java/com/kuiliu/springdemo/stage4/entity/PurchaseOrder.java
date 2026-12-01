package com.kuiliu.springdemo.stage4.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class PurchaseOrder {
    private Long id;
    private Long productId;
    private Integer quantity;
    private BigDecimal unitPrice;
    private String status;
    private BigDecimal totalAmount;
    private LocalDateTime createdAt;
}
