package com.kuiliu.springdemo.stage4.service;

import com.kuiliu.springdemo.stage4.exception.InsufficientStockException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class OrderServiceTest {

    @Autowired
    OrderService orderService;
    @Test
    public void placeOrderTest(){
        Long productId = 1L;
        int quantity = 7;
        try {
            orderService.placeOrder(productId, quantity);
        } catch (InsufficientStockException e) {
            e.printStackTrace();
        }
    }
}
