package com.example.banking.transfer.account;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.UUID;

@Service
public class AccountService {
    private static final Logger LOG = LoggerFactory.getLogger(AccountService.class);
    private static final Duration CACHE_TTL = Duration.ofSeconds(60);

    private final AccountRepository accountRepository;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;


    public AccountService(AccountRepository accountRepository, StringRedisTemplate stringRedisTemplate, ObjectMapper objectMapper) {
        this.accountRepository = accountRepository;
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
    }

    public AccountResponse getAccount(UUID id, String ownerSub) {
        //check the ownership
        if (!accountRepository.existByIdAndOwnerSub(id, ownerSub))
            throw accountNotFound();

        //read from Redis
        String redisKey = "account:info:" + id;
        try{
            String json = stringRedisTemplate.opsForValue().get(redisKey);
            if (json !=null && !json.isEmpty()){
                AccountResponse cached =
                        objectMapper.readValue(json, AccountResponse.class);
                if (cached != null) {
                    LOG.debug("Account cache hit {}",id);
                    return cached;
                }
            }
        }catch(DataAccessException | JacksonException e){
            LOG.warn("Account cache read failed for {}: {}",
                    id, e.getMessage());
        }

        //read from database and put to Redis
        AccountResponse account = accountRepository.findById(id,ownerSub)
                .orElseThrow(AccountService::accountNotFound);
        try{
            String json = objectMapper.writeValueAsString(account);
            stringRedisTemplate.opsForValue().set(redisKey,json,CACHE_TTL);
        }catch(DataAccessException | JacksonException e){
            LOG.warn("Account cache write failed for {}: {}",
                    id, e.getMessage());
        }
        return account;
    }

    private static ResponseStatusException accountNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
    }
}
