CREATE TABLE IF NOT EXISTS charging_stations (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    operator_name VARCHAR(255) NOT NULL,
    address VARCHAR(255) NOT NULL,
    city VARCHAR(255) NOT NULL,
    country VARCHAR(255) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    status VARCHAR(32) NOT NULL,
    source VARCHAR(64) NOT NULL,
    external_ocm_id BIGINT UNIQUE,
    amenities VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT
);

CREATE TABLE IF NOT EXISTS charging_points (
    id UUID PRIMARY KEY,
    station_id UUID NOT NULL REFERENCES charging_stations(id) ON DELETE CASCADE,
    code VARCHAR(128) NOT NULL,
    model VARCHAR(255) NOT NULL,
    max_total_power_kw DOUBLE PRECISION NOT NULL,
    firmware_version VARCHAR(128),
    online BOOLEAN NOT NULL
);

CREATE TABLE IF NOT EXISTS connectors (
    id UUID PRIMARY KEY,
    charging_point_id UUID NOT NULL REFERENCES charging_points(id) ON DELETE CASCADE,
    code VARCHAR(128) NOT NULL,
    connector_type VARCHAR(32) NOT NULL,
    max_power_kw DOUBLE PRECISION NOT NULL,
    voltagev INTEGER NOT NULL,
    amperagea INTEGER NOT NULL,
    price_per_kwh NUMERIC(10, 4) NOT NULL,
    currency VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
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
