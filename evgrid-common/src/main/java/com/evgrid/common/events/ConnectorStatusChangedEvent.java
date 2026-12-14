package com.evgrid.common.events;

import com.evgrid.common.model.ConnectorStatus;
import java.time.Instant;
import java.util.UUID;

public record ConnectorStatusChangedEvent(
        UUID stationId,
        String stationName,
        UUID chargingPointId,
        UUID connectorId,
        ConnectorStatus previousStatus,
        ConnectorStatus newStatus,
        String reason,
        Instant occurredAt
) {}
