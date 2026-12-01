package com.kuiliu.springdemo.hotcachelab.cache;

import com.kuiliu.springdemo.hotcachelab.model.LabProduct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;


@Component
public class LabProductCache {

    private static final Logger logger = LoggerFactory.getLogger(LabProductCache.class);
    private static final Duration PRODUCT_TTL = Duration.ofSeconds(60);
    private static final Duration NOT_FOUND_TTL = Duration.ofSeconds(15);
    private static final Duration REBUILD_LEASE = Duration.ofSeconds(3);
    private static final String NOT_FOUND_MARKER = "~NOT_FOUND~";

    // Checking ownership, writing the cache, and removing the token are one atomic operation.
    private static final DefaultRedisScript<Long> PUBLISH = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[2]) ~= ARGV[1] then
                return 0
            end
            redis.call('SET', KEYS[1], ARGV[2], 'PX', ARGV[3])
            redis.call('DEL', KEYS[2])
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> RELEASE = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;
    private final JsonMapper jsonMapper;

    public LabProductCache(StringRedisTemplate redis, JsonMapper jsonMapper) {
        this.redis = redis;
        this.jsonMapper = jsonMapper;
    }

    // Distinguishes three states: miss, cached absence, cached product.
    public record Lookup(boolean hit, LabProduct product) {}


    public Lookup read(long id) {
        String value = redis.opsForValue().get(dataKey(id));
        if (value == null) return new Lookup(false, null);

        if (NOT_FOUND_MARKER.equals(value)) {
            logger.info("[NULL_CACHE_HIT] key={}", dataKey(id));
            return new Lookup(true, null);
        }

        logger.info("[CACHE_HIT] key={}", dataKey(id));
        return new Lookup(true, jsonMapper.readValue(value, LabProduct.class));
    }

    // Returns the new token if acquired; null means another request owns the rebuild.
    public String tryAcquire(long id) {
        String token = UUID.randomUUID().toString();
        boolean acquired = Boolean.TRUE.equals(
                redis.opsForValue().setIfAbsent(loadKey(id), token, REBUILD_LEASE));
        if (!acquired) return null;

        logger.info("[REBUILD_ACQUIRED] key={}", loadKey(id));
        return token;
    }

    // A null product is a confirmed database absence, cached with a shorter TTL.
    public boolean publishIfOwner(long id, String token, LabProduct product) {
        String payload = product == null
                ? NOT_FOUND_MARKER : jsonMapper.writeValueAsString(product);

        // using randomTtl to avoid cache avalanche 缓存雪崩
        Duration ttl = product == null ? randomTtl(NOT_FOUND_TTL) : randomTtl(PRODUCT_TTL);

        Long result = redis.execute(PUBLISH, List.of(dataKey(id), loadKey(id)),
                token, payload, Long.toString(ttl.toMillis()));
        boolean published = Long.valueOf(1L).equals(result);

        if (!published) {
            logger.warn("[REBUILD_DISCARDED] key={}", dataKey(id));
        } else if (product == null) {
            logger.info("[NULL_CACHE_WRITE] key={}, ttl={}s", dataKey(id), ttl.toSeconds());
        } else {
            logger.info("[CACHE_WRITE] key={}, ttl={}s", dataKey(id), ttl.toSeconds());
        }
        return published;
    }

    public void releaseIfOwner(long id, String token) {
        try {
            redis.execute(RELEASE, List.of(loadKey(id)), token);
        } catch (DataAccessException ex) {
            // Cleanup failure must not replace the original result/error; the lease expires.
            logger.warn("Token release failed; lease will expire: {}", loadKey(id), ex);
        }
    }

    private String dataKey(long id) {
        return "hotcachelab:{product:" + id + "}:data";
    }

    private String loadKey(long id) {
        return "hotcachelab:{product:" + id + "}:load";
    }

    /**
     * This method is to generate a random TTL based on baseline TTL,
     * it's for avoiding cache avalanche 缓存雪崩
     * @param baseTtl
     * @return
     */
    private Duration randomTtl(Duration baseTtl) {
        long baseSeconds = baseTtl.toSeconds();

        //allow a variation of 20% in either direction
        long variation = baseSeconds / 5;

        long randomSeconds = ThreadLocalRandom.current().nextLong(baseSeconds - variation, baseSeconds + variation + 1);
        return Duration.ofSeconds(randomSeconds);
    }

    /**
     * to invalidate redis cache when successfully update product from MySQL
     * @param id
     */
    public void invalidate(long id) {
        Long deleted = redis.delete(List.of(dataKey(id),loadKey(id)));
        if (deleted == null){
            throw new IllegalStateException("Redis deletion was not executed");
        }
        logger.info("[CACHE_INVALIDATED] productId={}, deleted={}", id, deleted);
    }
}
