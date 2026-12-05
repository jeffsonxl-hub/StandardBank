CREATE TABLE notification (
                              event_id CHAR(36) NOT NULL PRIMARY KEY,
                              transfer_id CHAR(36) NOT NULL,
                              recipient_sub VARCHAR(255) NOT NULL,

                              amount DECIMAL(18, 2) NOT NULL,
                              currency VARCHAR(3) NOT NULL,

                              occurred_at DATETIME(6) NOT NULL,
                              created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

                              CONSTRAINT ck_notification_positive_amount CHECK (amount > 0),
                              CONSTRAINT ck_notification_currency CHECK (currency = 'CNY')
);

CREATE INDEX idx_notification_recipient
    ON notification (recipient_sub, created_at);