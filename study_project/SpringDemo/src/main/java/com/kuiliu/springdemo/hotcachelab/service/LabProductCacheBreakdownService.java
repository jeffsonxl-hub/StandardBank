package com.kuiliu.springdemo.hotcachelab.service;

import com.kuiliu.springdemo.hotcachelab.cache.LabProductCache;
import com.kuiliu.springdemo.hotcachelab.mapper.LabProductMapper;
import com.kuiliu.springdemo.hotcachelab.model.LabProduct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.concurrent.Semaphore;

/**
 * This service is an example to demostrate how to avoid cache breakedown 缓存击穿
 * Three things to remember:
 * - No token? Wait and check the cache again.
 * - Got the token? Check the cache again before querying MySQL.
 * - Token expired? Discard the database result and retry. An old owner cannot overwrite the cache.
 * finally also runs if MySQL or Redis throws an exception. After a successful publish, the Lua script has already removed the token, so the final release safely does nothing.
 */
@Service
public class LabProductCacheBreakdownService {

    private static final Logger logger = LoggerFactory.getLogger(LabProductCacheBreakdownService.class);
    private static final Duration WAIT_BUDGET = Duration.ofSeconds(2);

    private final LabProductMapper productMapper;
    private final LabProductCache cache;

    private final Semaphore rebuildSlots = new Semaphore(2);

    public LabProductCacheBreakdownService(LabProductMapper productMapper, LabProductCache cache) {
        this.productMapper = productMapper;
        this.cache = cache;
    }

    public LabProduct findById(long id) {
        validateId(id);
        long deadline = System.nanoTime() + WAIT_BUDGET.toNanos();

        while (true) {
            // 1. Read Redis: a cached product OR cached absence is a hit.
            var cached = cache.read(id);
            if (cached.hit()) return requireProduct(cached.product(), id);

            // 2. On a miss, compete for permission to query MySQL.
            checkDeadline(deadline);
            String token = cache.tryAcquire(id);
            if (token == null) {
                pause(25);
                continue;
            }

            try {
                // 3. Another request may have filled Redis before we acquired permission.
                cached = cache.read(id);
                if (cached.hit()) return requireProduct(cached.product(), id);

                // 4. Query MySQL; publish only while our token still owns the rebuild.
                LabProduct product = queryDatabase(id);
                if (!cache.publishIfOwner(id, token, product)) continue;

                return requireProduct(product, id);
            } finally {
                // 5. Always attempt cleanup; never remove another request's token.
                cache.releaseIfOwner(id, token);
            }
        }
    }

    private LabProduct queryDatabase(long id) {
        // No available seat: reject without querying MySQL.
        if (!rebuildSlots.tryAcquire()) {
            logger.warn("[DB_REBUILD_REJECTED] id={}", id);
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Database rebuild capacity is full; please retry later"
            );
        }

        try{
            // LAB ONLY: makes simultaneous requests overlap. Remove after the experiment.
            pause(1000);
            logger.info("[DB_QUERY] Find product by id {}", id);
            return productMapper.findById(id);
        }finally {
            //don't forget release rebuildSlots so that other request can get acquire.
            rebuildSlots.release();
            logger.info("[DB_REBUILD_FINISHED] id={}", id);
        }
    }

    private LabProduct requireProduct(LabProduct product, long id) {
        if (product == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found: " + id);
        }
        return product;
    }

    private void validateId(long id) {
        if (id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Product ID must be greater than 0");
        }
    }

    private void checkDeadline(long deadline) {
        // Bounds retrying, not the duration of individual Redis/MySQL calls.
        if (System.nanoTime() >= deadline) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Cache rebuild is busy; please retry");
        }
    }

    private void pause(long milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Request interrupted");
        }
    }
}
