package com.kuiliu.springdemo.stage4;

import com.kuiliu.springdemo.stage4.entity.Product;
import com.kuiliu.springdemo.stage4.mapper.ProductMapper;
import com.kuiliu.springdemo.stage4.service.OrderService;
import com.kuiliu.springdemo.stage4.exception.InsufficientStockException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent .*;

        import static org.junit.jupiter.api.Assertions .*;

@SpringBootTest
class OrderConcurrencyTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void twentyRequestsShouldCreateTenOrders() throws Exception {
        int initialStock = 10;
        int requestCount = 20;

        // 每次测试创建独立商品，避免依赖已有商品的数据。
        Product product = new Product();
        product.setName("concurrency-test-" + UUID.randomUUID());
        product.setPrice(new BigDecimal("199.00"));
        product.setStock(initialStock);

        assertEquals(1, productMapper.addProduct(product));
        assertNotNull(product.getId());

        Long productId = product.getId();

        ExecutorService executor =
                Executors.newFixedThreadPool(requestCount);

        // 确保所有工作线程都已到达起跑线。
        CountDownLatch ready = new CountDownLatch(requestCount);

        // 主线程放行后，工作线程一起开始调用业务方法。
        CountDownLatch start = new CountDownLatch(1);

        List<Future<Boolean>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < requestCount; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();

                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("等待开始信号超时");
                    }

                    try {
                        // 每次调用经过 Spring 代理，拥有独立事务。
                        orderService.placeOrder(productId, 1);
                        return true;
                    } catch (InsufficientStockException e) {
                        return false;
                    }
                }));
            }

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "部分工作线程未能及时准备完成");

            start.countDown();

            int successCount = 0;
            int insufficientStockCount = 0;

            // 限制所有任务的总等待时间，而不是每个任务各等 30 秒。
            long deadline =
                    System.nanoTime() + TimeUnit.SECONDS.toNanos(30);

            for (Future<Boolean> future : futures) {
                long remaining = deadline - System.nanoTime();

                if (remaining <= 0) {
                    throw new TimeoutException("并发测试整体超时");
                }

                if (future.get(remaining, TimeUnit.NANOSECONDS)) {
                    successCount++;
                } else {
                    insufficientStockCount++;
                }
            }

            Product updated = productMapper.findById(productId);
            assertNotNull(updated);

            Long orderCount = jdbcTemplate.queryForObject(
                    """
                            SELECT COUNT(*)
                            FROM purchase_orders
                            WHERE product_id = ?
                            """,
                    Long.class,
                    productId);

            Long purchasedQuantity = jdbcTemplate.queryForObject(
                    """
                            SELECT COALESCE(SUM(quantity), 0)
                            FROM purchase_orders
                            WHERE product_id = ?
                            """,
                    Long.class,
                    productId);

            assertAll(
                    () -> assertEquals(
                            initialStock, updated.getStock() + purchasedQuantity,
                            "初始库存应等于剩余库存加购买数量"),

                    () -> assertEquals(
                            0, updated.getStock().intValue(),
                            "最终库存必须为 0"),

                    () -> assertEquals(
                            10L, orderCount.longValue(),
                            "数据库中必须生成 10 条订单"),

                    () -> assertEquals(
                            10L, purchasedQuantity.longValue(),
                            "成功订单的购买总量必须为 10")
            );

            // 这两个变量在循环中被修改，直接在这里断言即可。
            assertEquals(10, successCount, "必须成功购买 10 次");
            assertEquals(
                    10, insufficientStockCount,
                    "必须有 10 次因库存不足失败");

            System.out.printf(
                    "成功=%d，库存不足=%d，剩余库存=%d，订单数=%d%n",
                    successCount,
                    insufficientStockCount,
                    updated.getStock(),
                    orderCount);

        } finally {
            // 异常时也释放可能仍在等待的工作线程。
            start.countDown();
            executor.shutdownNow();

            // 等工作线程退出后，才能安全清理测试数据。
            if (executor.awaitTermination(15, TimeUnit.SECONDS)) {
                jdbcTemplate.update(
                        "DELETE FROM purchase_orders WHERE product_id = ?",
                        productId);

                jdbcTemplate.update(
                        "DELETE FROM products WHERE id = ?",
                        productId);
            } else {
                System.err.println(
                        "工作线程尚未退出，保留测试数据，productId=" + productId);
            }
        }
    }
}