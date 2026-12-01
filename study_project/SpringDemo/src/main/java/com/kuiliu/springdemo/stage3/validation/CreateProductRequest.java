package com.kuiliu.springdemo.stage3.validation;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreateProductRequest(
        @NotBlank(message="The product name can't be blank")
        String name,

        @NotNull
        @DecimalMin(value="0.01",message="the minimum price is 0.01")
        BigDecimal price
) {
}
