package com.kuiliu.kafka.checkpoint;

import java.util.List;
import java.util.Properties;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;

final class CheckpointConfig {
    static final String TOPIC = "checkpoint-orders";
    static final int PARTITIONS = 3;
    static final List<String> GROUPS = List.of("trade", "search");

    static Properties kafkaProperties() {
        Properties props = new Properties();
        props.put("bootstrap.servers", System.getenv().getOrDefault(
                "KAFKA_BOOTSTRAP_SERVERS", "localhost:9092,localhost:9094,localhost:9096"));
        return props;
    }

    static LettuceConnectionFactory redisConnection() {
        var connection = new LettuceConnectionFactory(
                System.getenv().getOrDefault("REDIS_HOST", "localhost"),
                Integer.parseInt(System.getenv().getOrDefault("REDIS_PORT", "6379")));
        connection.afterPropertiesSet();
        return connection;
    }
}
