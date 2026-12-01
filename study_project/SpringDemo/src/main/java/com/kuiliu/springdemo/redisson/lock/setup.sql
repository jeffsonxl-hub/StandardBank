CREATE DATABASE IF NOT EXISTS lock_demo
    DEFAULT CHARACTER SET utf8mb4;

USE lock_demo;

CREATE TABLE product_stock (
                               product_id BIGINT NOT NULL PRIMARY KEY,
                               stock INT NOT NULL
) ENGINE = InnoDB;

INSERT INTO product_stock(product_id, stock)
VALUES (1001, 10);