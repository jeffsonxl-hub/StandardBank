package com.kuiliu.springdemo.redisson.lock;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.redisson.config.SingleServerConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Configuration
public class RedissonConfig {
    @Bean(destroyMethod = "shutdown")
    public RedissonClient redissonClient(
            @Value("${app.redisson.address}") String address,
            @Value("${app.redisson.password:}") String password,
            @Value("${app.redisson.database:0}") int database,
            @Value("${app.redisson.watchdog-timeout-ms:30000}")
            long watchdogTimeout) {

        Config config = new Config();
        config.setLockWatchdogTimeout(watchdogTimeout);

        SingleServerConfig server = config.useSingleServer()
                .setAddress(address)
                .setDatabase(database)
                .setConnectTimeout(3000)
                .setTimeout(3000);

        if (StringUtils.hasText(password)) {
            server.setPassword(password);
        }

        return Redisson.create(config);
    }
}
