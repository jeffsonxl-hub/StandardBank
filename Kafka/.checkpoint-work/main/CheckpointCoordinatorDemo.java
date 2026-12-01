package com.kuiliu.kafka.checkpoint;

import org.springframework.data.redis.core.StringRedisTemplate;

public class CheckpointCoordinatorDemo {
    private final CheckpointStore store;

    public CheckpointCoordinatorDemo(CheckpointStore store) {
        this.store = store;
    }

    public static void main(String[] args) throws InterruptedException {
        var connection = CheckpointConfig.redisConnection();
        try {
            var store = new CheckpointStore(new StringRedisTemplate(connection));
            var coordinator = new CheckpointCoordinatorDemo(store);
            while (true) {
                System.out.println("分区业务水位线：" + store.watermarks());
                for (String checkpoint : store.pendingCheckpoints()) {
                    coordinator.reconcile(checkpoint);
                }
                Thread.sleep(1000);
            }
        } finally {
            connection.destroy();
        }
    }

    boolean reconcile(String checkpoint) {
        // 每个系统的每个分区都到达同一个 Checkpoint，才能对账。
        if (!store.allArrived(checkpoint)) return false;
        var trade = store.snapshot("trade", checkpoint);
        var search = store.snapshot("search", checkpoint);
        boolean matched = trade.equals(search);
        System.out.printf("[%s] 对账：交易订单数=%d，搜索订单数=%d，结果=%s%n",
                checkpoint, trade.size(), search.size(), matched ? "一致" : "不一致，保持暂停");
        if (matched) store.release(checkpoint);
        return matched;
    }
}
