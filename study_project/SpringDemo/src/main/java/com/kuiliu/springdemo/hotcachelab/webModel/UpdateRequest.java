package com.kuiliu.springdemo.hotcachelab.webModel;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateRequest(
        @NotBlank @Size(max=100) String name,
        @NotBlank @Size(max=500) String description
) {
}
