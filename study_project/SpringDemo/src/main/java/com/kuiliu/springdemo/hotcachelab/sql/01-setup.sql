CREATE DATABASE redis_cache_lab
    CHARACTER SET utf8mb4;

CREATE TABLE redis_cache_lab.product (
                                         id          BIGINT PRIMARY KEY AUTO_INCREMENT,
                                         name        VARCHAR(100) NOT NULL,
                                         description VARCHAR(500) NOT NULL,
                                         updated_at  TIMESTAMP NOT NULL
                                             DEFAULT CURRENT_TIMESTAMP
                                             ON UPDATE CURRENT_TIMESTAMP
);

INSERT INTO redis_cache_lab.product (name, description)
VALUES
    ('Spring Handbook', 'A beginner guide to Spring applications.'),
    ('Redis Handbook', 'A beginner guide to Redis caching.');

SELECT id, name, description
FROM redis_cache_lab.product
ORDER BY id;