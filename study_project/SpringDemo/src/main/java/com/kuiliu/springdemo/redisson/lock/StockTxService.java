package com.kuiliu.springdemo.redisson.lock;


import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StockTxService {

    private final JdbcTemplate jdbcTemplate;

    public StockTxService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            timeout = 5,
            rollbackFor = Exception.class
    )
    public boolean deduct(Long productId) {
        int rows = jdbcTemplate.update("""
                UPDATE product_stock
                SET stock = stock - 1
                WHERE product_id = ?
                  AND stock > 0
                """, productId);

        return rows == 1;
    }
}
