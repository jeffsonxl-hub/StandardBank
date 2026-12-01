package com.kuiliu.springdemo.hotcachelab.outbox;

public record CacheInvalidationTask(long id, long productId, int attempts) {
}
