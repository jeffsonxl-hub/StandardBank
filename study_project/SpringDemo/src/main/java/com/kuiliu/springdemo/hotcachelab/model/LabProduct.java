package com.kuiliu.springdemo.hotcachelab.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LabProduct {

    private long id;
    private String name;
    private String description;
    private LocalDateTime updatedAt;
    public LabProduct() {
    }
    public LabProduct(long id, String name, String description) {
        this.id = id;
    }
}
