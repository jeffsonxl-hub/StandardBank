CREATE TABLE outbox_event (
                              id UUID PRIMARY KEY,

                              transfer_id UUID NOT NULL REFERENCES transfer_record(id),
                              event_type VARCHAR(64) NOT NULL,
                              payload JSONB NOT NULL,

                              created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                              published_at TIMESTAMPTZ,

                              CONSTRAINT uk_outbox_transfer_event
                                  UNIQUE (transfer_id, event_type)
);

CREATE INDEX idx_outbox_unpublished
    ON outbox_event (created_at, id)
    WHERE published_at IS NULL;