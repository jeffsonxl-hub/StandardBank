package com.kuiliu.kafka.checkpoint;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

class CheckpointDemoTest {
    private final Map<String, Map<Object, Object>> data = new HashMap<>();
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class,
            withSettings().mockMaker("mock-maker-subclass"));
    private final CheckpointStore store = new CheckpointStore(redis);
    private final TopicPartition p0 = new TopicPartition("checkpoint-orders", 0);
    private final TopicPartition p1 = new TopicPartition("checkpoint-orders", 1);
    private final MockConsumer<String, String> consumer = new MockConsumer<>(OffsetResetStrategy.EARLIEST);
    private final CheckpointConsumerDemo worker = new CheckpointConsumerDemo(consumer, store, "trade", 0);

    @SuppressWarnings("unchecked")
    CheckpointDemoTest() {
        HashOperations<String, Object, Object> hash = mock(HashOperations.class,
                withSettings().mockMaker("mock-maker-subclass"));
        when(redis.opsForHash()).thenReturn(hash);
        when(hash.get(anyString(), any())).thenAnswer(c -> bucket(c.getArgument(0)).get(c.getArgument(1)));
        when(hash.entries(anyString())).thenAnswer(c -> new HashMap<>(bucket(c.getArgument(0))));
        doAnswer(c -> {
            bucket(c.getArgument(0)).put(c.getArgument(1), c.getArgument(2));
            return null;
        }).when(hash).put(anyString(), any(), any());
        doAnswer(c -> {
            bucket(c.getArgument(0)).putAll(c.getArgument(1));
            return null;
        }).when(hash).putAll(anyString(), anyMap());
        when(hash.putIfAbsent(anyString(), any(), any())).thenAnswer(c ->
                bucket(c.getArgument(0)).putIfAbsent(c.getArgument(1), c.getArgument(2)) == null);
        when(hash.delete(anyString(), any())).thenAnswer(c ->
                bucket(c.getArgument(0)).remove(c.getArgument(1)) == null ? 0L : 1L);
        consumer.assign(List.of(p0, p1));
        consumer.updateBeginningOffsets(Map.of(p0, 0L, p1, 0L));
        consumer.seek(p0, 0);
        consumer.seek(p1, 0);
    }

    @Test
    void stopsAtCheckpointEvenWhenFollowingMessagesAreAlreadyPolled() throws Exception {
        worker.processBatch(batch(p0, order(p0, 0, "PAID"), marker(p0, 1), order(p0, 2, "SHIPPED")));
        assertEquals("PAID", store.orders("trade").get("ORDER-0"));
        assertEquals(2, store.nextOffset("trade", 0, 0));
        assertEquals(2, consumer.position(p0));
        assertEquals(2, consumer.committed(Set.of(p0)).get(p0).offset());
        assertTrue(consumer.paused().contains(p0));
        assertEquals("CP-1", store.waiting("trade", 0));

        store.release("CP-1");
        worker.resumeReleased();
        assertFalse(consumer.paused().contains(p0));
        worker.processBatch(batch(p0, order(p0, 2, "SHIPPED")));
        assertEquals("SHIPPED", store.orders("trade").get("ORDER-0"));
    }

    @Test
    void pausesOnlyThePartitionThatReachedTheBarrier() throws Exception {
        worker.processBatch(new ConsumerRecords<>(Map.of(
                p0, List.of(marker(p0, 0)), p1, List.of(order(p1, 0, "PAID")))));
        assertTrue(consumer.paused().contains(p0));
        assertFalse(consumer.paused().contains(p1));
        assertEquals("PAID", store.orders("trade").get("ORDER-1"));
    }

    @Test
    void staysPausedUntilCoordinatorReleasesTheCheckpoint() throws Exception {
        worker.processBatch(batch(p0, marker(p0, 0)));
        worker.resumeReleased();
        assertTrue(consumer.paused().contains(p0));
        assertFalse(new CheckpointCoordinatorDemo(store).reconcile("CP-1"));
        assertFalse(store.released("CP-1"));
    }

    @Test
    void coordinatorWaitsForEveryGroupAndPartitionThenSnapshotsBeforeRelease() {
        store.processOrder("trade", "ORDER-0", "PAID");
        store.processOrder("search", "ORDER-0", "PAID");
        arriveAllExceptLast();
        var coordinator = new CheckpointCoordinatorDemo(store);
        assertFalse(coordinator.reconcile("CP-1"));
        store.arrive("search", 2, "CP-1", 8);
        assertTrue(coordinator.reconcile("CP-1"));
        assertTrue(store.released("CP-1"));
        assertEquals("PAID", bucket(CheckpointStore.PREFIX + "snapshot:CP-1:trade").get("ORDER-0"));
    }

    @Test
    void differentBusinessSnapshotsKeepTheBarrierClosed() {
        store.processOrder("trade", "ORDER-0", "PAID");
        store.processOrder("search", "ORDER-0", "CREATED");
        arriveAllExceptLast();
        store.arrive("search", 2, "CP-1", 8);
        assertFalse(new CheckpointCoordinatorDemo(store).reconcile("CP-1"));
        assertFalse(store.released("CP-1"));
    }

    @Test
    void restartRestoresBothBusinessPositionAndUnreleasedBarrier() {
        store.arrive("trade", 0, "CP-1", 12);
        consumer.seek(p0, 100);
        worker.restore(List.of(p0));
        assertEquals(12, consumer.position(p0));
        assertTrue(consumer.paused().contains(p0));
    }

    @Test
    void restartContinuesWhenTheStoredBarrierWasAlreadyReleased() {
        store.arrive("trade", 0, "CP-1", 12);
        store.release("CP-1");
        worker.restore(List.of(p0));
        assertEquals(12, consumer.position(p0));
        assertFalse(consumer.paused().contains(p0));
    }

    @Test
    void computesLowerAndUpperWatermarksSeparatelyForEachPartition() {
        store.saveNextOffset("trade", 0, 10);
        store.saveNextOffset("search", 0, 4);
        store.saveNextOffset("trade", 1, 3);
        store.saveNextOffset("search", 1, 8);
        assertEquals(new CheckpointStore.Watermark(4, 10), store.watermarks().get(0));
        assertEquals(new CheckpointStore.Watermark(3, 8), store.watermarks().get(1));
    }

    @Test
    void alreadyProcessedBusinessRecordsAreSkipped() throws Exception {
        store.saveNextOffset("trade", 0, 2);
        worker.processBatch(batch(p0, order(p0, 0, "PAID")));
        assertTrue(store.orders("trade").isEmpty());
        assertEquals(2, store.nextOffset("trade", 0, 0));
    }

    @Test
    void bothSystemsAlignSnapshotAndThenProcessTheMessagesAfterTheBarrier() throws Exception {
        TopicPartition p2 = new TopicPartition(p0.topic(), 2);
        var partitions = List.of(p0, p1, p2);
        consumer.assign(partitions);
        consumer.updateBeginningOffsets(Map.of(p0, 0L, p1, 0L, p2, 0L));
        var searchConsumer = new MockConsumer<String, String>(OffsetResetStrategy.EARLIEST);
        searchConsumer.assign(partitions);
        searchConsumer.updateBeginningOffsets(Map.of(p0, 0L, p1, 0L, p2, 0L));
        var searchWorker = new CheckpointConsumerDemo(searchConsumer, store, "search", 0);

        for (var p : partitions) {
            consumer.seek(p, 0);
            searchConsumer.seek(p, 0);
            var records = batch(p, order(p, 0, "PAID"), marker(p, 1), order(p, 2, "SHIPPED"));
            worker.processBatch(records);
            searchWorker.processBatch(records);
        }
        assertEquals(3, consumer.paused().size());
        assertEquals(3, searchConsumer.paused().size());
        assertTrue(new CheckpointCoordinatorDemo(store).reconcile("CP-1"));

        worker.resumeReleased();
        searchWorker.resumeReleased();
        assertTrue(consumer.paused().isEmpty());
        assertTrue(searchConsumer.paused().isEmpty());
        for (var p : partitions) {
            worker.processBatch(batch(p, order(p, 2, "SHIPPED")));
            searchWorker.processBatch(batch(p, order(p, 2, "SHIPPED")));
        }
        assertEquals(store.orders("trade"), store.orders("search"));
        assertEquals("SHIPPED", store.orders("trade").get("ORDER-0"));
        assertEquals("PAID", bucket(CheckpointStore.PREFIX + "snapshot:CP-1:trade").get("ORDER-0"));
    }

    @Test
    void businessFailureDoesNotAdvanceRedisOrKafkaProgress() {
        var hash = redis.opsForHash();
        doThrow(new IllegalStateException("业务写入失败")).when(hash)
                .put(CheckpointStore.PREFIX + "orders:trade", "ORDER-0", "PAID");
        assertThrows(IllegalStateException.class,
                () -> worker.processBatch(batch(p0, order(p0, 0, "PAID"))));
        assertEquals(0, store.nextOffset("trade", 0, 0));
        assertNull(consumer.committed(Set.of(p0)).get(p0));
    }

    private void arriveAllExceptLast() {
        for (int p = 0; p < 3; p++) store.arrive("trade", p, "CP-1", 8);
        for (int p = 0; p < 2; p++) store.arrive("search", p, "CP-1", 8);
    }

    private Map<Object, Object> bucket(String key) {
        return data.computeIfAbsent(key, k -> new HashMap<>());
    }

    private ConsumerRecord<String, String> order(TopicPartition p, long offset, String status) {
        return new ConsumerRecord<>(p.topic(), p.partition(), offset, "ORDER-" + p.partition(), status);
    }

    private ConsumerRecord<String, String> marker(TopicPartition p, long offset) {
        var record = new ConsumerRecord<>(p.topic(), p.partition(), offset, "CP-1", "CHECKPOINT");
        record.headers().add("checkpoint", "CP-1".getBytes(StandardCharsets.UTF_8));
        return record;
    }

    @SafeVarargs
    private final ConsumerRecords<String, String> batch(TopicPartition p, ConsumerRecord<String, String>... records) {
        return new ConsumerRecords<>(Map.of(p, List.of(records)));
    }
}
