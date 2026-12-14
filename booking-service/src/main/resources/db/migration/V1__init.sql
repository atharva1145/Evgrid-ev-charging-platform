CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE IF NOT EXISTS connector_locks (
    connector_id UUID PRIMARY KEY,
    last_locked_at TIMESTAMPTZ NOT NULL,
    version BIGINT
);

CREATE TABLE IF NOT EXISTS bookings (
    id UUID PRIMARY KEY,
    station_id UUID NOT NULL,
    station_name VARCHAR(255) NOT NULL,
    connector_id UUID NOT NULL,
    connector_code VARCHAR(128) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    vehicle_plate VARCHAR(64),
    status VARCHAR(32) NOT NULL,
    slot_start TIMESTAMPTZ NOT NULL,
    slot_end TIMESTAMPTZ NOT NULL,
    hold_expires_at TIMESTAMPTZ,
    hold_key VARCHAR(255),
    hold_token VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT,
    CONSTRAINT chk_booking_slot_valid CHECK (slot_end > slot_start),
    CONSTRAINT no_overlapping_active_bookings EXCLUDE USING gist (
        connector_id WITH =,
        tstzrange(slot_start, slot_end, '[)') WITH &&
    ) WHERE (status IN ('HOLD', 'CONFIRMED', 'ACTIVE'))
);

CREATE INDEX IF NOT EXISTS idx_booking_connector_window ON bookings(connector_id, slot_start, slot_end);
CREATE INDEX IF NOT EXISTS idx_booking_status_expiry ON bookings(status, hold_expires_at);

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
