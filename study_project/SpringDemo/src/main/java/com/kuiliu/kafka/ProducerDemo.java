package com.kuiliu.kafka;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

public class ProducerDemo {

    public static void main(String[] args) {
        // 1. 配置连接地址和序列化方式
        Properties props = new Properties();
        props.put("bootstrap.servers",
                "localhost:9092,localhost:9094,localhost:9096");
        props.put("key.serializer",
                "org.apache.kafka.common.serialization.StringSerializer");
        props.put("value.serializer",
                "org.apache.kafka.common.serialization.StringSerializer");

        props.put("acks", "all");
        props.put("enable.idempotence", "true");

        // 新增：启用生产者拦截器
        props.put(
                "interceptor.classes",
                LoggingProducerInterceptor.class.getName()
        );

        // 2. 创建生产者，结束时自动关闭
        try (KafkaProducer<String, String> producer =
                     new KafkaProducer<>(props)) {

            String[] events = {"CREATED", "PAID", "SHIPPED"};

            List<Future<RecordMetadata>> results = new ArrayList<>();
            for (String event : events) {

                // 3. 创建消息：Topic、key、value
                ProducerRecord<String, String> record =
                        new ProducerRecord<>(
                                "client-basics-lab",
                                "ORDER-1001",
                                event
                        );
                results.add(producer.send(record));

                // 4. 发送，并等待发送结果
               // RecordMetadata result = producer.send(record).get();

                }

            // 全部提交后，再等待并检查发送结果
            for (Future<RecordMetadata> result : results) {
                RecordMetadata metadata = result.get();

                System.out.printf(
                        "发送成功：partition=%d, offset=%d%n",
                        metadata.partition(),
                        metadata.offset()
                );

            }
        } catch (ExecutionException | InterruptedException e) {
            throw new RuntimeException(e);
        }
    }
}
