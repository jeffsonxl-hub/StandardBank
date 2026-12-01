package com.kuiliu.kafka.stream;
import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.KafkaStreams;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.Topology;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Grouped;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.KTable;
import org.apache.kafka.streams.kstream.Produced;

public class OrderStreamDemo {
    public static void main(String[] args) throws Exception {

        // 1. 配置应用身份、连接地址和状态目录
        Properties props = new Properties();

        props.put(
                StreamsConfig.APPLICATION_ID_CONFIG,
                "order-paid-count-lab-v1"
        );

        props.put(
                StreamsConfig.BOOTSTRAP_SERVERS_CONFIG,
                "localhost:9092,localhost:9094,localhost:9096"
        );

        props.put(
                StreamsConfig.STATE_DIR_CONFIG,
                System.getProperty("user.home")
                        + "/kafka-practice/streams/state"
        );

        // 内部 Topic 的副本数
        props.put(StreamsConfig.REPLICATION_FACTOR_CONFIG, 3);

        // 没有有效消费进度时，从最早保留的消息开始
        props.put("auto.offset.reset", "earliest");

        // 实验时禁用状态缓存，便于观察每次计数更新
        props.put("statestore.cache.max.bytes", 0L);

        // 2. 定义输入流
        StreamsBuilder builder = new StreamsBuilder();

        KStream<String, String> orders = builder.stream(
                "streams-orders-input",
                Consumed.with(Serdes.String(), Serdes.String())
        );

        // 3. 过滤：只保留格式符合约定的 PAID 事件
        KStream<String, String> paidOrders =
                orders.filter((userId, value) -> {

                    if (userId == null || value == null) {
                        return false;
                    }

                    String[] fields = value.split(",", -1);

                    return !userId.isBlank()
                            && fields.length == 2
                            && !fields[0].isBlank()
                            && "PAID".equals(fields[1]);
                });

        // 4. 按原来的用户 Key 分组，并维护累计计数
        KTable<String, Long> counts = paidOrders
                .groupByKey(
                        Grouped.with(
                                Serdes.String(),
                                Serdes.String()
                        )
                )
                .count();

        // 5. 将表的更新转换成输出流
        KStream<String, String> output = counts
                .toStream()
                .mapValues(count -> Long.toString(count));

        // 仅用于练习观察，不作为可靠的外部业务操作
        output.peek((userId, count) ->
                System.out.printf(
                        "统计更新：userId=%s, paidEventCount=%s%n",
                        userId,
                        count
                )
        );

        // 6. 写入结果 Topic
        output.to(
                "streams-user-paid-count",
                Produced.with(
                        Serdes.String(),
                        Serdes.String()
                )
        );

        // 7. 构建并打印处理拓扑
        Topology topology = builder.build();

        System.out.println("处理拓扑：");
        System.out.println(topology.describe());

        KafkaStreams streams = new KafkaStreams(topology, props);
        CountDownLatch shutdown = new CountDownLatch(1);

        // Ctrl+C 时尝试正常关闭
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            streams.close(Duration.ofSeconds(15));
            shutdown.countDown();
        }));

        streams.setStateListener((newState, oldState) ->
                System.out.printf(
                        "应用状态：%s → %s%n",
                        oldState,
                        newState
                )
        );

        streams.start();

        System.out.println("Streams 应用已启动，按 Ctrl+C 停止。");
        shutdown.await();
    }
}
