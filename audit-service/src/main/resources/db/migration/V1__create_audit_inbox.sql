CREATE TABLE IF NOT EXISTS processed_messages (
    event_id     UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS audit_entries (
    id                UUID PRIMARY KEY,
    event_type        VARCHAR(120) NOT NULL,
    subject           VARCHAR(240) NOT NULL,
    correlation_id    VARCHAR(64),
    event_occurred_at TIMESTAMPTZ  NOT NULL,
    received_at       TIMESTAMPTZ  NOT NULL,
    payload           TEXT         NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_audit_entries_received_at
    ON audit_entries (received_at DESC);