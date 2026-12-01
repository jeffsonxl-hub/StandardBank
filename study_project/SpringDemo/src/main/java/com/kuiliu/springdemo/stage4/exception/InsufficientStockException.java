package com.kuiliu.springdemo.stage4.exception;

public class InsufficientStockException extends Exception {

    public InsufficientStockException(String message) {
        super(message);
    }

    public  InsufficientStockException() {
        super("Insufficient products in stock");
    }
}
