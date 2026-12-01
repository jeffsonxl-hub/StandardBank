package com.kuiliu.kafka.checkpoint;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 每个分区依次发送：账期内订单 → 同一个 Checkpoint → 挡板后的订单。 */
public class CheckpointProducerDemo {
    public static void main(String[] args) throws Exception {
        String checkpoint = args.length > 0 ? args[0] : "CP-" + Instant.now().toEpochMilli();
        var props = CheckpointConfig.kafkaProperties();
        props.put("key.serializer", "org.apache.kafka.common.serialization.StringSerializer");
        props.put("value.serializer", "org.apache.kafka.common.serialization.StringSerializer");
        props.put("acks", "all");
        props.put("enable.idempotence", "true");

        try (var producer = new KafkaProducer<String, String>(props)) {
            for (int p = 0; p < CheckpointConfig.PARTITIONS; p++) {
                String orderId = checkpoint + "-ORDER-" + p;
                producer.send(new ProducerRecord<>(CheckpointConfig.TOPIC, p, orderId, "PAID")).get();

                var marker = new ProducerRecord<>(CheckpointConfig.TOPIC, p, checkpoint, "CHECKPOINT");
                marker.headers().add("checkpoint", checkpoint.getBytes(StandardCharsets.UTF_8));
                producer.send(marker).get();

                producer.send(new ProducerRecord<>(CheckpointConfig.TOPIC, p, orderId, "SHIPPED")).get();
                System.out.printf("分区 %d 已发送：PAID -> %s -> SHIPPED%n", p, checkpoint);
            }
        }
        System.out.println("本次 Checkpoint：" + checkpoint);
    }
}
