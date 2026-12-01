package com.kuiliu.kafka.redisoffset;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRebalanceListener;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

public class RedisOffsetConsumerDemo {
    static final String TOPIC = "redis-offset-orders";
    static final String BOOTSTRAP_SERVERS = System.getenv().getOrDefault(
            "KAFKA_BOOTSTRAP_SERVERS", "localhost:9092,localhost:9094,localhost:9096");

    public static void main(String[] args) {
        String groupId = args.length > 0 ? args[0] : "redis-business-offset-group";

        // 1. 连接 Redis；与 SpringDemo 已有示例一样，直接运行 main 即可。
        LettuceConnectionFactory connection = new LettuceConnectionFactory(
                System.getenv().getOrDefault("REDIS_HOST", "localhost"),
                Integer.parseInt(System.getenv().getOrDefault("REDIS_PORT", "6379")));
        connection.afterPropertiesSet();
        StringRedisTemplate redis = new StringRedisTemplate(connection);
        RedisBusinessOffsetStore offsets = new RedisBusinessOffsetStore(redis, groupId);
        OrderService orders = new OrderService(redis);

        Properties props = new Properties();
        props.put("bootstrap.servers", BOOTSTRAP_SERVERS);
        props.put("group.id", groupId);
        props.put("key.deserializer", "org.apache.kafka.common.serialization.StringDeserializer");
        props.put("value.deserializer", "org.apache.kafka.common.serialization.StringDeserializer");
        props.put("enable.auto.commit", "false");
        props.put("auto.offset.reset", "earliest");

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(List.of(TOPIC), new ConsumerRebalanceListener() {
                @Override
                public void onPartitionsRevoked(Collection<TopicPartition> partitions) {
                }

                @Override
                public void onPartitionsAssigned(Collection<TopicPartition> partitions) {
                    // 重启或 Rebalance 后，在第一次拉取前恢复业务进度。
                    replayIfAhead(consumer, offsets, partitions);
                }
            });

            while (true) {
                // 2. Kafka 位置超前时回放；位置落后时由 processBatch 过滤重复。
                replayIfAhead(consumer, offsets, consumer.assignment());
                var records = consumer.poll(Duration.ofSeconds(1));
                // 3. 处理订单 → 保存 Redis 业务进度 → 提交 Kafka 进度。
                processBatch(consumer, records, offsets, orders);
            }
        } finally {
            connection.destroy();
        }
    }

    static void replayIfAhead(Consumer<String, String> consumer,
            RedisBusinessOffsetStore offsets, Collection<TopicPartition> partitions) {
        var beginnings = consumer.beginningOffsets(partitions);
        for (TopicPartition partition : partitions) {
            long businessNext = offsets.nextOffset(partition, beginnings.get(partition));
            long kafkaPosition = consumer.position(partition);
            if (kafkaPosition > businessNext) {
                System.out.printf("回放：%s, Kafka位置=%d, 业务待处理位置=%d%n",
                        partition, kafkaPosition, businessNext);
                consumer.seek(partition, businessNext);
            }
        }
    }

    static void processBatch(Consumer<String, String> consumer,
            ConsumerRecords<String, String> records, RedisBusinessOffsetStore offsets,
            OrderService orders) {
        var beginnings = consumer.beginningOffsets(records.partitions());
        for (TopicPartition partition : records.partitions()) {
            long nextOffset = offsets.nextOffset(partition, beginnings.get(partition));
            for (var record : records.records(partition)) {
                if (record.offset() < nextOffset) {
                    System.out.printf("跳过重复：%s, offset=%d%n", partition, record.offset());
                    continue;
                }

                // 业务失败就直接抛出，后面的两次进度写入都不会执行。
                orders.process(record.key(), record.value());
                nextOffset = record.offset() + 1;
                offsets.saveNextOffset(partition, nextOffset);
            }
            // 明确按分区提交，避免把其他分区尚未完成的业务一并确认。
            consumer.commitSync(Map.of(partition, new OffsetAndMetadata(nextOffset)));
        }
    }
}
