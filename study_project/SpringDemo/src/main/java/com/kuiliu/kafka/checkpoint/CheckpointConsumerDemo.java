package com.kuiliu.kafka.checkpoint;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRebalanceListener;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.springframework.data.redis.core.StringRedisTemplate;

public class CheckpointConsumerDemo {
    private final Consumer<String, String> consumer;
    private final CheckpointStore store;
    private final String group;
    private final long delayMillis;

    public CheckpointConsumerDemo(Consumer<String, String> consumer, CheckpointStore store,
            String group, long delayMillis) {
        this.consumer = consumer;
        this.store = store;
        this.group = group;
        this.delayMillis = delayMillis;
    }

    public static void main(String[] args) throws InterruptedException {
        String group = args.length > 0 ? args[0] : "trade";
        long delay = args.length > 1 ? Long.parseLong(args[1]) : 0;
        var connection = CheckpointConfig.redisConnection();
        var store = new CheckpointStore(new StringRedisTemplate(connection));
        var props = CheckpointConfig.kafkaProperties();
        props.put("group.id", "checkpoint-demo-" + group);
        props.put("key.deserializer", "org.apache.kafka.common.serialization.StringDeserializer");
        props.put("value.deserializer", "org.apache.kafka.common.serialization.StringDeserializer");
        props.put("enable.auto.commit", "false");
        props.put("auto.offset.reset", "earliest");

        try (var consumer = new KafkaConsumer<String, String>(props)) {
            var worker = new CheckpointConsumerDemo(consumer, store, group, delay);
            consumer.subscribe(List.of(CheckpointConfig.TOPIC), new ConsumerRebalanceListener() {
                @Override public void onPartitionsRevoked(Collection<TopicPartition> partitions) {}
                @Override public void onPartitionsAssigned(Collection<TopicPartition> partitions) {
                    worker.restore(partitions);
                }
            });
            while (true) {
                worker.resumeReleased();
                // 即使所有分区都暂停，仍然 poll，维持消费者组成员身份。
                worker.processBatch(consumer.poll(Duration.ofMillis(300)));
            }
        } finally {
            connection.destroy();
        }
    }

    void processBatch(ConsumerRecords<String, String> records) throws InterruptedException {
        var beginnings = consumer.beginningOffsets(records.partitions());
        for (TopicPartition partition : records.partitions()) {
            if (consumer.paused().contains(partition)) continue;
            int p = partition.partition();
            long next = store.nextOffset(group, p, beginnings.get(partition));
            for (var record : records.records(partition)) {
                if (record.offset() < next) continue;
                var header = record.headers().lastHeader("checkpoint");
                if (header != null) {
                    String checkpoint = new String(header.value(), StandardCharsets.UTF_8);
                    next = record.offset() + 1;
                    // pause 不会撤回本批已拉取消息：seek + break 保留挡板之后的数据。
                    consumer.seek(partition, next);
                    consumer.pause(List.of(partition));
                    store.arrive(group, p, checkpoint, next);
                    System.out.printf("[%s] 到达 %s，暂停分区 %d，nextOffset=%d%n", group, checkpoint, p, next);
                    break;
                }

                if (delayMillis > 0) Thread.sleep(delayMillis);
                store.processOrder(group, record.key(), record.value());
                next = record.offset() + 1;
                store.saveNextOffset(group, p, next);
            }
            consumer.commitSync(Map.of(partition, new OffsetAndMetadata(next)));
        }
    }

    void restore(Collection<TopicPartition> partitions) {
        var beginnings = consumer.beginningOffsets(partitions);
        consumer.resume(partitions);
        for (TopicPartition partition : partitions) {
            int p = partition.partition();
            consumer.seek(partition, store.nextOffset(group, p, beginnings.get(partition)));
            String checkpoint = store.waiting(group, p);
            if (checkpoint != null && !store.released(checkpoint)) {
                consumer.pause(List.of(partition));
            }
        }
    }

    void resumeReleased() {
        for (TopicPartition partition : List.copyOf(consumer.paused())) {
            int p = partition.partition();
            String checkpoint = store.waiting(group, p);
            if (checkpoint != null && store.released(checkpoint)) {
                store.clearWaiting(group, p);
                consumer.resume(List.of(partition));
                System.out.printf("[%s] %s 对账完成，恢复分区 %d%n", group, checkpoint, p);
            }
        }
    }
}
