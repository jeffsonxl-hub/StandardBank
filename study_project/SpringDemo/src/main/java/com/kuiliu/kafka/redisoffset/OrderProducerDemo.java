package com.kuiliu.kafka.redisoffset;

import java.util.Properties;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 发送一笔订单的三个状态，配合 RedisOffsetConsumerDemo 观察处理进度。 */
public class OrderProducerDemo {
    public static void main(String[] args) throws Exception {
        Properties props = new Properties();
        props.put("bootstrap.servers", RedisOffsetConsumerDemo.BOOTSTRAP_SERVERS);
        props.put("key.serializer", "org.apache.kafka.common.serialization.StringSerializer");
        props.put("value.serializer", "org.apache.kafka.common.serialization.StringSerializer");
        props.put("acks", "all");
        props.put("enable.idempotence", "true");

        String orderId = args.length > 0 ? args[0] : "ORDER-1001";
        try (KafkaProducer<String, String> producer = new KafkaProducer<>(props)) {
            for (String status : new String[]{"CREATED", "PAID", "SHIPPED"}) {
                var result = producer.send(new ProducerRecord<>(
                        RedisOffsetConsumerDemo.TOPIC, orderId, status)).get();
                System.out.printf("发送订单：%s, %s, partition=%d, offset=%d%n",
                        orderId, status, result.partition(), result.offset());
            }
        }
    }
}
