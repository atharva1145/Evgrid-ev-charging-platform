package com.evgrid.common.events;

import com.evgrid.common.model.SessionStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SessionLifecycleEvent(
        UUID sessionId,
        UUID bookingId,
        UUID stationId,
        UUID connectorId,
        String userId,
        SessionStatus status,
        double totalEnergyKwh,
        long durationSeconds,
        long idleMinutes,
        BigDecimal idleFeeAmount,
        BigDecimal pricePerKwh,
        BigDecimal totalAmount,
        String currency,
        Instant occurredAt
) {}
