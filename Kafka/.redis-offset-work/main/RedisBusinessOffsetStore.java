package com.kuiliu.kafka.redisoffset;

import org.apache.kafka.common.TopicPartition;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Redis 保存的是下一条待处理的 Offset，与 Kafka 提交 Offset 的含义一致。 */
public class RedisBusinessOffsetStore {
    private final StringRedisTemplate redis;
    private final String key;

    public RedisBusinessOffsetStore(StringRedisTemplate redis, String groupId) {
        this.redis = redis;
        this.key = "kafka:business-offset:" + groupId;
    }

    public long nextOffset(TopicPartition partition, long beginningOffset) {
        Object value = redis.opsForHash().get(key, field(partition));
        return value == null ? beginningOffset : Long.parseLong(value.toString());
    }

    public void saveNextOffset(TopicPartition partition, long nextOffset) {
        redis.opsForHash().put(key, field(partition), Long.toString(nextOffset));
    }

    private String field(TopicPartition partition) {
        return partition.topic() + ":" + partition.partition();
    }
}
