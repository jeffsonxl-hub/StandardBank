package com.kuiliu.springdemo.stage3.validation;

import java.util.List;

public record ApiError(String code, List<String> messages) {
}
