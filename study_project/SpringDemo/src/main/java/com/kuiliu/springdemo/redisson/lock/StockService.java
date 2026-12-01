package com.kuiliu.springdemo.redisson.lock;

import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.TimeUnit;

@Service
public class StockService {
    private static final Logger LOG = LoggerFactory.getLogger(StockService.class);

    private final RedissonClient redissonClient;
    private final StockTxService stockTxService;
    private final String LOCK_KEY_PREFIX = "demo:dev:lock:stock:";

    public StockService(RedissonClient redissonClient, StockTxService stockTxService) {
        this.redissonClient = redissonClient;
        this.stockTxService = stockTxService;
    }

    public void buy(Long productId) {
        String lockKey = LOCK_KEY_PREFIX + productId;
        RLock lock = redissonClient.getLock(lockKey);
        boolean acquired = false;

        try {
            //at the most wait for 2 second,
            //No leaseTime, use watchdog to extend lock time

            acquired = lock.tryLock(2, TimeUnit.SECONDS);
            if (!acquired) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Too many orders in the same time, please try later.");
            }

            boolean success = stockTxService.deduct(productId);
            if (!success) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "The product is out of order.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The process is interrupted.", e);
        } finally {
            if (acquired) {
                try {
                    if (lock.isHeldByCurrentThread()) {
                        lock.unlock();
                    } else {
                        LOG.error("The current thread no longer hold the lock, productId={}", productId);
                    }
                } catch (RuntimeException e) {
                    // 不覆盖原有业务异常。
                    // 解锁失败必须记录，生产中应接入监控。
                    LOG.error("Failed to release the lock, productId={}", productId, e);
                }
            }
        }
    }

}
