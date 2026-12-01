package com.kuiliu.kafka;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;

import java.time.Duration;
import java.util.List;
import java.util.Properties;

public class ConsumerDemo {

    public static void main(String[] args) {

        String groupId = args.length > 0
                ? args[0]
                : "java-basics-group";

        // 1. 配置连接、消费者组和反序列化方式
        Properties props = new Properties();
        props.put("bootstrap.servers",
                "localhost:9092,localhost:9094,localhost:9096");
        props.put("group.id", groupId);
        props.put("key.deserializer",
                "org.apache.kafka.common.serialization.StringDeserializer");
        props.put("value.deserializer",
                "org.apache.kafka.common.serialization.StringDeserializer");

        props.put("enable.auto.commit", "false");
        props.put("auto.offset.reset", "earliest");

        props.put(
                "interceptor.classes",
                LoggingConsumerInterceptor.class.getName()
        );

        // 2. 创建消费者
        try (KafkaConsumer<String, String> consumer =
                     new KafkaConsumer<>(props)) {

            // 3. 订阅 Topic
            consumer.subscribe(List.of("client-basics-lab"));

            System.out.println("开始消费，group.id=" + groupId);

            while (true) {

                // 4. 拉取一批消息
                ConsumerRecords<String, String> records =
                        consumer.poll(Duration.ofSeconds(1));

                // 5. 处理本批消息，用打印模拟业务
                for (ConsumerRecord<String, String> record : records) {
                    System.out.printf(
                            "收到消息：key=%s, value=%s, "
                                    + "partition=%d, offset=%d%n",
                            record.key(),
                            record.value(),
                            record.partition(),
                            record.offset()
                    );
                }

                // 6. 整批处理成功后提交进度
                if (!records.isEmpty()) {
                    consumer.commitSync();
                    System.out.println("消费进度已提交。");
                }
            }
        }
    }
}

