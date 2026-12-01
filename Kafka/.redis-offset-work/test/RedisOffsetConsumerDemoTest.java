package com.kuiliu.kafka.redisoffset;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.MockConsumer;
import org.apache.kafka.clients.consumer.OffsetResetStrategy;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RedisOffsetConsumerDemoTest {
    private final Map<String, Object> hashes = new HashMap<>();
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class,
            withSettings().mockMaker("mock-maker-subclass"));
    private final TopicPartition partition = new TopicPartition("redis-offset-orders", 0);
    private final RedisBusinessOffsetStore offsets = new RedisBusinessOffsetStore(redis, "test-group");
    private final OrderService orders = new OrderService(redis);
    private final MockConsumer<String, String> consumer = new MockConsumer<>(OffsetResetStrategy.EARLIEST);

    @SuppressWarnings("unchecked")
    RedisOffsetConsumerDemoTest() {
        HashOperations<String, Object, Object> hash = mock(HashOperations.class);
        when(redis.opsForHash()).thenReturn(hash);
        when(hash.get(anyString(), any())).thenAnswer(call ->
                hashes.get(call.getArgument(0) + "/" + call.getArgument(1)));
        doAnswer(call -> {
            hashes.put(call.getArgument(0) + "/" + call.getArgument(1), call.getArgument(2));
            return null;
        }).when(hash).put(anyString(), any(), any());
        consumer.assign(List.of(partition));
        consumer.updateBeginningOffsets(Map.of(partition, 0L));
        consumer.seek(partition, 0);
    }

    @Test
    void replaysWhenKafkaPositionIsAheadOfBusinessProgress() {
        offsets.saveNextOffset(partition, 10);
        consumer.seek(partition, 20);
        RedisOffsetConsumerDemo.replayIfAhead(consumer, offsets, List.of(partition));
        assertEquals(10, consumer.position(partition));
    }

    @Test
    void skipsDuplicatesAndProcessesOnlyTheUnfinishedRecords() {
        offsets.saveNextOffset(partition, 2);
        var batch = batch(record(0, "old", "CREATED"), record(1, "old", "PAID"),
                record(2, "new", "PAID"));
        RedisOffsetConsumerDemo.processBatch(consumer, batch, offsets, orders);
        assertFalse(hashes.containsKey("kafka:redis-offset-demo:orders/old"));
        assertEquals("PAID", hashes.get("kafka:redis-offset-demo:orders/new"));
        assertEquals(3, offsets.nextOffset(partition, 0));
        assertEquals(3, consumer.committed(java.util.Set.of(partition)).get(partition).offset());
    }

    @Test
    void businessFailureDoesNotAdvanceEitherOffset() {
        offsets.saveNextOffset(partition, 2);
        OrderService failingOrders = new OrderService(redis) {
            @Override public void process(String orderId, String status) {
                throw new IllegalStateException("业务写入失败");
            }
        };
        assertThrows(IllegalStateException.class, () -> RedisOffsetConsumerDemo.processBatch(
                consumer, batch(record(2, "order", "PAID")), offsets, failingOrders));
        assertEquals(2, offsets.nextOffset(partition, 0));
        assertNull(consumer.committed(java.util.Set.of(partition)).get(partition));
    }

    @Test
    void acceptsLegitimateGapsInRecordOffsets() {
        offsets.saveNextOffset(partition, 1);
        RedisOffsetConsumerDemo.processBatch(consumer,
                batch(record(3, "order", "PAID")), offsets, orders);
        assertEquals("PAID", hashes.get("kafka:redis-offset-demo:orders/order"));
        assertEquals(4, offsets.nextOffset(partition, 0));
    }

    @Test
    void keepsEachPartitionProgressIndependent() {
        TopicPartition second = new TopicPartition(partition.topic(), 1);
        consumer.assign(List.of(partition, second));
        consumer.updateBeginningOffsets(Map.of(partition, 0L, second, 0L));
        offsets.saveNextOffset(partition, 10);
        offsets.saveNextOffset(second, 30);
        consumer.seek(partition, 20);
        consumer.seek(second, 25);
        RedisOffsetConsumerDemo.replayIfAhead(consumer, offsets, List.of(partition, second));
        assertEquals(10, consumer.position(partition));
        assertEquals(25, consumer.position(second));
    }

    @Test
    void missingBusinessProgressReplaysFromTheAvailableBeginning() {
        consumer.updateBeginningOffsets(Map.of(partition, 700L));
        consumer.seek(partition, 900);
        RedisOffsetConsumerDemo.replayIfAhead(consumer, offsets, List.of(partition));
        assertEquals(700, consumer.position(partition));
    }

    private ConsumerRecord<String, String> record(long offset, String key, String status) {
        return new ConsumerRecord<>(partition.topic(), partition.partition(), offset, key, status);
    }

    @SafeVarargs
    private final ConsumerRecords<String, String> batch(ConsumerRecord<String, String>... records) {
        return new ConsumerRecords<>(Map.of(partition, List.of(records)));
    }
}
