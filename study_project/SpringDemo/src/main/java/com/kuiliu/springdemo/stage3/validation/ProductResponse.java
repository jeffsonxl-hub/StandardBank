package com.kuiliu.springdemo.stage3.validation;

import java.math.BigDecimal;

public record ProductResponse(long id, String name, BigDecimal price) {
}
