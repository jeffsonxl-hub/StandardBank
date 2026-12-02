CREATE TABLE transfer_record (
                                 id UUID PRIMARY KEY,

                                 initiator_sub VARCHAR(255) NOT NULL,
                                 idempotency_key VARCHAR(64) NOT NULL,

                                 from_account_id UUID NOT NULL REFERENCES account(id),
                                 to_account_id UUID NOT NULL REFERENCES account(id),

                                 amount NUMERIC(18, 2) NOT NULL,
                                 currency VARCHAR(3) NOT NULL CHECK (currency = 'CNY'),

                                 created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                 CONSTRAINT ck_transfer_positive_amount
                                     CHECK (amount > 0),

                                 CONSTRAINT ck_transfer_different_accounts
                                     CHECK (from_account_id <> to_account_id),

                                 CONSTRAINT uk_transfer_initiator_key
                                     UNIQUE (initiator_sub, idempotency_key)
);