package com.evgrid.session.dto;

import com.evgrid.common.model.ConnectorType;
import com.evgrid.common.model.SessionStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class SessionDtos {
    private SessionDtos() {}

    public record StartSessionRequest(
            UUID bookingId,
            @NotNull UUID connectorId,
            @NotBlank String userId,
            String vehicleModel,
            @DecimalMin("20.0") @DecimalMax("250.0") Double batteryCapacityKwh,
            @DecimalMin("1.0") @DecimalMax("95.0") Double initialSocPercent,
            @DecimalMin("10.0") @DecimalMax("100.0") Double targetSocPercent
    ) {}

    public record SessionView(
            UUID id,
            UUID bookingId,
            UUID stationId,
            String stationName,
            UUID connectorId,
            String connectorCode,
            ConnectorType connectorType,
            String userId,
            String vehicleModel,
            SessionStatus status,
            double maxPowerKw,
            double currentPowerKw,
            double voltageV,
            double currentA,
            double energyDeliveredKwh,
            double batteryCapacityKwh,
            double initialSocPercent,
            double socPercent,
            double targetSocPercent,
            double batteryTempC,
            BigDecimal pricePerKwh,
            BigDecimal runningCost,
            long idleMinutes,
            BigDecimal idleFeePerMinute,
            BigDecimal idleFeeAmount,
            String currency,
            Instant startedAt,
            Instant endedAt,
            Instant lastTelemetryAt,
            long durationSeconds
    ) {}

    public record StationEnergyStat(
            UUID stationId,
            String stationName,
            long sessionCount,
            double totalEnergyKwh
    ) {}

    public record SessionAnalyticsSummary(
            long totalSessions,
            long activeChargingSessions,
            long pausedSessions,
            long completedSessions,
            double totalEnergyDeliveredKwh,
            double averageSessionKwh,
            List<StationEnergyStat> stationBreakdown
    ) {}
}
