CREATE TABLE funds_command_result (
                                      command_id UUID PRIMARY KEY,
                                      saga_id UUID NOT NULL,
                                      event_type VARCHAR(64) NOT NULL,
                                      payload JSONB NOT NULL,
                                      created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                      published_at TIMESTAMPTZ
);