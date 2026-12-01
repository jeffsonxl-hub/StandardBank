package com.kuiliu.kafka;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.apache.kafka.clients.consumer.ConsumerInterceptor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.Header;

public class LoggingConsumerInterceptor
        implements ConsumerInterceptor<String, String> {

    @Override
    public void configure(Map<String, ?> configs) {
        System.out.println("[消费者拦截器] 初始化");
        for (String key : configs.keySet()) {
            System.out.println("Key: " + key + " Config :" + configs.get(key));
        }
        configs.forEach((key, value) -> {System.out.println("Key: " + key + " Config :" + value.toString());});
    }

    @Override
    public ConsumerRecords<String, String> onConsume(
            ConsumerRecords<String, String> records) {

        for (ConsumerRecord<String, String> record : records) {

            Header header = record.headers().lastHeader("source");

            String source = header == null || header.value() == null
                    ? "未设置"
                    : new String(
                    header.value(),
                    StandardCharsets.UTF_8
            );

            System.out.printf(
                    "[消费者拦截器] 业务处理前：value=%s, source=%s, "
                            + "partition=%d, offset=%d%n",
                    record.value(),
                    source,
                    record.partition(),
                    record.offset()
            );
        }

        // 原样返回，交给业务代码处理
        return records;
    }

    @Override
    public void onCommit(
            Map<TopicPartition, OffsetAndMetadata> offsets) {

        offsets.forEach((partition, progress) ->
                System.out.printf(
                        "[消费者拦截器] 已提交进度："
                                + "topic=%s, partition=%d, nextOffset=%d%n",
                        partition.topic(),
                        partition.partition(),
                        progress.offset()
                )
        );
    }

    @Override
    public void close() {
        System.out.println("[消费者拦截器] 关闭");
    }
}
