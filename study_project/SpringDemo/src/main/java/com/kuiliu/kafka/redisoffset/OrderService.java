package com.kuiliu.kafka.redisoffset;

import org.springframework.data.redis.core.StringRedisTemplate;

/** 用覆盖订单状态的方式模拟幂等业务写入。 */
public class OrderService {
    private final StringRedisTemplate redis;

    public OrderService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void process(String orderId, String status) {
        redis.opsForHash().put("kafka:redis-offset-demo:orders", orderId, status);
        System.out.printf("处理订单：orderId=%s, status=%s%n", orderId, status);
    }
}
