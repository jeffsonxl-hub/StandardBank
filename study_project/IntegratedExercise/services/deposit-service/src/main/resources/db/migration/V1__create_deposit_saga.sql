CREATE TABLE deposit_saga (
                              id UUID PRIMARY KEY,

                              initiator_sub VARCHAR(255) NOT NULL,
                              idempotency_key VARCHAR(64) NOT NULL,
                              source_account_id UUID NOT NULL,

                              amount NUMERIC(18, 2) NOT NULL CHECK (amount > 0),
                              currency VARCHAR(3) NOT NULL CHECK (currency = 'CNY'),
                              term_months INTEGER NOT NULL CHECK (term_months = 12),

                              status VARCHAR(32) NOT NULL CHECK (
                                  status IN (
                                             'RESERVING_FUNDS',
                                             'CREATING_DEPOSIT',
                                             'CAPTURING_FUNDS',
                                             'ACTIVATING_DEPOSIT',
                                             'RELEASING_FUNDS',
                                             'COMPLETED',
                                             'FAILED'
                                      )
                                  ),

                              failure_reason TEXT,

                              created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                              updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                              CONSTRAINT uk_deposit_saga_initiator_key
                                  UNIQUE (initiator_sub, idempotency_key)
);