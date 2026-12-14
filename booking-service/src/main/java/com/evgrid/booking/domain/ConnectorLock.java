package com.evgrid.booking.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "connector_locks")
public class ConnectorLock {

    @Id
    private UUID connectorId;

    @Column(nullable = false)
    private Instant lastLockedAt = Instant.now();

    @Version
    private Long version;

    public ConnectorLock() {}

    public ConnectorLock(UUID connectorId) {
        this.connectorId = connectorId;
        this.lastLockedAt = Instant.now();
    }

    public UUID getConnectorId() { return connectorId; }
    public void setConnectorId(UUID connectorId) { this.connectorId = connectorId; }

    public Instant getLastLockedAt() { return lastLockedAt; }
    public void setLastLockedAt(Instant lastLockedAt) { this.lastLockedAt = lastLockedAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
