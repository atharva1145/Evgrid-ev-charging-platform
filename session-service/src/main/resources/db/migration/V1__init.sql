CREATE TABLE IF NOT EXISTS charging_sessions (
    id UUID PRIMARY KEY,
    booking_id UUID,
    station_id UUID NOT NULL,
    station_name VARCHAR(255) NOT NULL,
    connector_id UUID NOT NULL,
    connector_code VARCHAR(128) NOT NULL,
    connector_type VARCHAR(32) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    vehicle_model VARCHAR(255),
    status VARCHAR(32) NOT NULL,
    max_power_kw DOUBLE PRECISION NOT NULL,
    current_power_kw DOUBLE PRECISION NOT NULL,
    voltagev DOUBLE PRECISION NOT NULL,
    currenta DOUBLE PRECISION NOT NULL,
    energy_delivered_kwh DOUBLE PRECISION NOT NULL,
    battery_capacity_kwh DOUBLE PRECISION NOT NULL,
    initial_soc_percent DOUBLE PRECISION NOT NULL,
    soc_percent DOUBLE PRECISION NOT NULL,
    target_soc_percent DOUBLE PRECISION NOT NULL,
    battery_tempc DOUBLE PRECISION NOT NULL,
    price_per_kwh NUMERIC(10, 4) NOT NULL,
    running_cost NUMERIC(10, 2) NOT NULL,
    idle_minutes BIGINT NOT NULL DEFAULT 0,
    idle_fee_per_minute NUMERIC(10, 4) NOT NULL DEFAULT 0.2500,
    idle_fee_amount NUMERIC(10, 2) NOT NULL DEFAULT 0.00,
    currency VARCHAR(16) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    completed_charging_at TIMESTAMPTZ,
    ended_at TIMESTAMPTZ,
    last_telemetry_at TIMESTAMPTZ NOT NULL,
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
