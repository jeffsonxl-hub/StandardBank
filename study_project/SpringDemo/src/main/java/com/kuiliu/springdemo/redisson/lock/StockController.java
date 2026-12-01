package com.kuiliu.springdemo.redisson.lock;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
@RestController
@RequestMapping("/products")
public class StockController {

    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @PostMapping("/{productId}/buy")
    public Map<String, Object> buy(
            @PathVariable("productId") Long productId) {

        if (productId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "商品 ID 必须大于 0"
            );
        }

        stockService.buy(productId);

        return Map.of(
                "message", "购买成功",
                "productId", productId
        );
    }
}