-- Run once in MySQL, after 01-setup.sql.
CREATE TABLE redis_cache_lab.cache_outbox (
                                              id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                              product_id BIGINT NOT NULL,
                                              status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
                                              attempts INT NOT NULL DEFAULT 0,
                                              next_retry_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
                                              last_error VARCHAR(1000) NULL,
                                              created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
                                              processed_at DATETIME(3) NULL,
                                              INDEX idx_outbox_pending (status, next_retry_at, id)
) ENGINE = InnoDB;

-- Both tables must use a transactional engine (InnoDB).
SELECT TABLE_NAME, ENGINE
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = 'redis_cache_lab'
  AND TABLE_NAME IN ('product', 'cache_outbox');
