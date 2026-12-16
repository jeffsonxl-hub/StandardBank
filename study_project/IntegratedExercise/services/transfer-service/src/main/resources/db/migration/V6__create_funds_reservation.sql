CREATE TABLE funds_reservation (
                                   saga_id UUID PRIMARY KEY,
                                   account_id UUID NOT NULL REFERENCES account(id),
                                   initiator_sub VARCHAR(255) NOT NULL,

                                   amount NUMERIC(18, 2) NOT NULL CHECK (amount > 0),
                                   currency VARCHAR(3) NOT NULL CHECK (currency = 'CNY'),

                                   status VARCHAR(16) NOT NULL CHECK (
                                       status IN ('RESERVED', 'CAPTURED', 'RELEASED')
                                       ),

                                   created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                   updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_funds_reservation_active_account
    ON funds_reservation (account_id)
    WHERE status = 'RESERVED';