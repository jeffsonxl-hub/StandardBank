package com.kuiliu.kafka.checkpoint;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.redis.core.StringRedisTemplate;

public class CheckpointStore {
    public static final String PREFIX = "kafka:checkpoint-demo:";
    private final StringRedisTemplate redis;

    public CheckpointStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public record Watermark(long lower, long upper) {}

    // 与方案二相同，记录“下一条待处理 Offset”。本示例只处理一个固定 Topic。
    public void saveNextOffset(String group, int partition, long offset) {
        redis.opsForHash().put(PREFIX + "offsets:" + group, "" + partition, "" + offset);
    }

    public long nextOffset(String group, int partition, long beginning) {
        Object value = redis.opsForHash().get(PREFIX + "offsets:" + group, "" + partition);
        return value == null ? beginning : Long.parseLong(value.toString());
    }

    // 两份 Hash 模拟交易数据库与搜索索引，覆盖订单状态体现幂等业务写入。
    public void processOrder(String group, String order, String status) {
        redis.opsForHash().put(PREFIX + "orders:" + group, order, status);
        System.out.printf("[%s] 处理订单：%s -> %s%n", group, order, status);
    }

    public Map<Object, Object> orders(String group) {
        return redis.opsForHash().entries(PREFIX + "orders:" + group);
    }

    public void arrive(String group, int partition, String checkpoint, long nextOffset) {
        saveNextOffset(group, partition, nextOffset);
        redis.opsForHash().put(PREFIX + "waiting:" + group, "" + partition, checkpoint);
        redis.opsForHash().put(PREFIX + "arrivals:" + checkpoint, group + ":" + partition, "" + nextOffset);
        redis.opsForHash().putIfAbsent(PREFIX + "checkpoints", checkpoint, "OPEN");
    }

    public boolean allArrived(String checkpoint) {
        var arrivals = redis.opsForHash().entries(PREFIX + "arrivals:" + checkpoint);
        for (String group : CheckpointConfig.GROUPS) {
            for (int p = 0; p < CheckpointConfig.PARTITIONS; p++) {
                if (!arrivals.containsKey(group + ":" + p)) return false;
            }
        }
        return true;
    }

    public List<String> pendingCheckpoints() {
        return redis.opsForHash().entries(PREFIX + "checkpoints").entrySet().stream()
                .filter(entry -> "OPEN".equals(entry.getValue()))
                .map(entry -> entry.getKey().toString()).toList();
    }

    public boolean released(String checkpoint) {
        return "RELEASED".equals(redis.opsForHash().get(PREFIX + "checkpoints", checkpoint));
    }

    public void release(String checkpoint) {
        redis.opsForHash().put(PREFIX + "checkpoints", checkpoint, "RELEASED");
    }

    public String waiting(String group, int partition) {
        Object checkpoint = redis.opsForHash().get(PREFIX + "waiting:" + group, "" + partition);
        return checkpoint == null ? null : checkpoint.toString();
    }

    public void clearWaiting(String group, int partition) {
        redis.opsForHash().delete(PREFIX + "waiting:" + group, "" + partition);
    }

    public Map<Object, Object> snapshot(String group, String checkpoint) {
        var snapshot = orders(group);
        if (!snapshot.isEmpty()) {
            redis.opsForHash().putAll(PREFIX + "snapshot:" + checkpoint + ":" + group, snapshot);
        }
        return snapshot;
    }

    // 只在同一分区内，比较不同系统的业务进度。
    public Map<Integer, Watermark> watermarks() {
        Map<Integer, Watermark> result = new LinkedHashMap<>();
        for (int p = 0; p < CheckpointConfig.PARTITIONS; p++) {
            long lower = Long.MAX_VALUE;
            long upper = 0;
            for (String group : CheckpointConfig.GROUPS) {
                long progress = nextOffset(group, p, 0);
                lower = Math.min(lower, progress);
                upper = Math.max(upper, progress);
            }
            result.put(p, new Watermark(lower, upper));
        }
        return result;
    }
}
