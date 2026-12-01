package com.kuiliu.springdemo.hotcachelab.service;

import com.kuiliu.springdemo.hotcachelab.mapper.LabProductMapper;
import com.kuiliu.springdemo.hotcachelab.model.LabProduct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;

/**
 * This service is an example to demonstrate how to avoid cache penetration 缓存穿透
 * Remember:
 * Cache the answer “doesn’t exist,” not just the answer “exists.”
 */
@Service
public class LabProductCachePenetrationService {

    private static final Logger logger = LoggerFactory.getLogger(LabProductCachePenetrationService.class);

    private static final Duration CACHE_TTL = Duration.ofSeconds(60);
    //NOT FOUND
    private static final Duration NOT_FOUND_TTL = Duration.ofSeconds(15);
    private static final String NOT_FOUND_MARKER = "~NOT_FOUND~";

    private final LabProductMapper productMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final JsonMapper jsonMapper;
    public LabProductCachePenetrationService(LabProductMapper productMapper, StringRedisTemplate stringRedisTemplate, JsonMapper jsonMapper) {
        this.productMapper = productMapper;
        this.stringRedisTemplate = stringRedisTemplate;
        this.jsonMapper = jsonMapper;
    }

    public LabProduct findById(long id) {
        if (id <=0){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Product ID must be greater than 0");
        }

        //fetch from redis
        String redisKey = "hotcachelab:{product:" + id + "}:data";
        String cachedJson = stringRedisTemplate.opsForValue().get(redisKey);
        //to avoid cache penetration 缓存穿透
        if (NOT_FOUND_MARKER.equals(cachedJson)){
            logger.info("[NULL_CACHE_HIT] KEY = {}", redisKey);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Product not found: " + id);
        }
        if (cachedJson != null){
            logger.info("[CACHE_HIT KEY = {}", redisKey);
            return jsonMapper.readValue(cachedJson, LabProduct.class);
        }


        //A cache miss means we need to query from MySQL
        logger.info("[CACHE_MISS] KEY = {}",redisKey);
        logger.info("[DB_QUERY] Find product by id {}",id);

        LabProduct product = productMapper.findById(id);
        if (null == product){
            //cache NOT FOUND MARKER
            stringRedisTemplate.opsForValue().set(redisKey,NOT_FOUND_MARKER,NOT_FOUND_TTL);
            logger.info("[NULL_CACHE_WRITE] KEY = {}, ttl=15s", redisKey);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Product not found: " + id);
        }

        //convert the product to JSON and cache it in Redis for 60 seconds
        String json = jsonMapper.writeValueAsString(product);
        stringRedisTemplate.opsForValue().set(redisKey,json,CACHE_TTL);
        return product;
    }
}
