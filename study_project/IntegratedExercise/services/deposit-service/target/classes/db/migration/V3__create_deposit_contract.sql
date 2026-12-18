CREATE TABLE deposit_contract (
                                  saga_id UUID PRIMARY KEY REFERENCES deposit_saga(id),
                                  initiator_sub VARCHAR(255) NOT NULL,
                                  amount NUMERIC(18, 2) NOT NULL,
                                  currency VARCHAR(3) NOT NULL,
                                  term_months INTEGER NOT NULL,
                                  status VARCHAR(16) NOT NULL
                                      CHECK (status IN ('PENDING', 'ACTIVE', 'CANCELLED')),
                                  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                  activated_at TIMESTAMPTZ
);