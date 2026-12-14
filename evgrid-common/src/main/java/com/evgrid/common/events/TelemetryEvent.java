package com.evgrid.common.events;

import com.evgrid.common.model.SessionStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TelemetryEvent(
        UUID sessionId,
        UUID stationId,
        UUID connectorId,
        String userId,
        SessionStatus status,
        double powerKw,
        double voltageV,
        double currentA,
        double energyDeliveredKwh,
        double socPercent,
        double batteryTempC,
        BigDecimal runningCost,
        Instant timestamp
) {}
