CREATE TABLE outbox_event (
                              id UUID PRIMARY KEY,

                              saga_id UUID NOT NULL REFERENCES deposit_saga(id),
                              event_type VARCHAR(64) NOT NULL,
                              payload JSONB NOT NULL,

                              created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                              published_at TIMESTAMPTZ,

                              CONSTRAINT uk_outbox_saga_event
                                  UNIQUE (saga_id, event_type)
);

CREATE INDEX idx_outbox_unpublished
    ON outbox_event (created_at, id)
    WHERE published_at IS NULL;