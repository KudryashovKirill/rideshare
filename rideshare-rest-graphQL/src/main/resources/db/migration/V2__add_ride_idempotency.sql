CREATE TABLE ride_idempotency (
    principal_id VARCHAR(200) NOT NULL,
    operation VARCHAR(80) NOT NULL,
    operation_key UUID NOT NULL,
    request_fingerprint CHAR(64) NOT NULL,
    state VARCHAR(16) NOT NULL CHECK (state IN ('IN_PROGRESS', 'COMPLETED')),
    ride_id UUID,
    response_payload TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    expires_at TIMESTAMPTZ NOT NULL DEFAULT (clock_timestamp() + INTERVAL '24 hours'),
    PRIMARY KEY (principal_id, operation, operation_key),
    CHECK ((state = 'IN_PROGRESS' AND ride_id IS NULL AND response_payload IS NULL)
        OR (state = 'COMPLETED' AND ride_id IS NOT NULL AND response_payload IS NOT NULL))
);

CREATE INDEX idx_ride_idempotency_expiry ON ride_idempotency(expires_at);