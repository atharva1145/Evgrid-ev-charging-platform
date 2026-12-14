CREATE TABLE IF NOT EXISTS payments (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL,
    booking_id UUID,
    station_id UUID,
    user_id VARCHAR(255) NOT NULL,
    invoice_number VARCHAR(64) NOT NULL UNIQUE,
    energy_kwh DOUBLE PRECISION NOT NULL,
    price_per_kwh NUMERIC(10, 4) NOT NULL,
    energy_cost NUMERIC(10, 2) NOT NULL,
    session_fee NUMERIC(10, 2) NOT NULL,
    idle_minutes BIGINT NOT NULL DEFAULT 0,
    idle_fee NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    tax_amount NUMERIC(10, 2) NOT NULL,
    total_amount NUMERIC(10, 2) NOT NULL,
    currency VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL,
    gateway_provider VARCHAR(128) NOT NULL,
    gateway_intent_id VARCHAR(128),
    payment_method_token VARCHAR(128),
    failure_reason VARCHAR(500),
    idempotency_key VARCHAR(255) UNIQUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    paid_at TIMESTAMPTZ,
    version BIGINT
);

CREATE TABLE IF NOT EXISTS outbox_events (
    id UUID PRIMARY KEY,
    topic VARCHAR(255) NOT NULL,
    event_key VARCHAR(255) NOT NULL,
    event_type VARCHAR(512) NOT NULL,
    payload_json TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    retry_count INTEGER NOT NULL,
    last_error VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_outbox_status_created ON outbox_events(status, created_at);
