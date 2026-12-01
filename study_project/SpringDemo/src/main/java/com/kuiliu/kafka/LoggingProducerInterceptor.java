package com.kuiliu.kafka;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.apache.kafka.clients.producer.ProducerInterceptor;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;

public class LoggingProducerInterceptor
        implements ProducerInterceptor<String, String> {

    @Override
    public void configure(Map<String, ?> configs) {
        System.out.println("[生产者拦截器] 初始化");
        for (String key : configs.keySet()) {
            System.out.println("Key: " + key + " Config :" + configs.get(key));
        }
    }

    @Override
    public ProducerRecord<String, String> onSend(
            ProducerRecord<String, String> record) {

        System.out.printf(
                "[生产者拦截器] 准备发送：topic=%s, key=%s, value=%s%n",
                record.topic(),
                record.key(),
                record.value()
        );

        // 添加来源信息；先删除同名 header，避免重复添加
        record.headers().remove("source");
        record.headers().add(
                "source",
                "java-practice".getBytes(StandardCharsets.UTF_8)
        );

        return record;
    }

    @Override
    public void onAcknowledgement(
            RecordMetadata metadata,
            Exception exception) {

        if (exception != null) {
            System.out.println(
                    "[生产者拦截器] 发送失败：" + exception.getMessage()
            );
            return;
        }

        System.out.printf(
                "[生产者拦截器] 收到发送确认：partition=%d, offset=%d%n",
                metadata.partition(),
                metadata.offset()
        );
    }

    @Override
    public void close() {
        System.out.println("[生产者拦截器] 关闭");
    }
}