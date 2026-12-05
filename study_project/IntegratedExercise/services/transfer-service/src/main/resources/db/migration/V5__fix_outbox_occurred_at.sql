UPDATE outbox_event
SET payload = (payload - 'occuredAt')
    || jsonb_build_object('occurredAt', payload -> 'occuredAt')
WHERE event_type = 'transfer.completed.v1'
  AND published_at IS NULL
  AND payload ? 'occuredAt'
  AND NOT (payload ? 'occurredAt');