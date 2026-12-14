package com.evgrid.station.dto;

import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.common.model.ConnectorType;
import com.evgrid.common.model.StationStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class StationDtos {
    private StationDtos() {}

    public record CreateConnectorRequest(
            @NotBlank String code,
            @NotNull ConnectorType connectorType,
            @Positive double maxPowerKw,
            @Positive int voltageV,
            @Positive int amperageA,
            @NotNull @DecimalMin("0.01") BigDecimal pricePerKwh,
            String currency
    ) {}

    public record CreateChargingPointRequest(
            @NotBlank String code,
            @NotBlank String model,
            @Positive double maxTotalPowerKw,
            String firmwareVersion,
            @Valid List<CreateConnectorRequest> connectors
    ) {}

    public record CreateStationRequest(
            @NotBlank String name,
            @NotBlank String operatorName,
            @NotBlank String address,
            @NotBlank String city,
            @NotBlank String country,
            @DecimalMin("-90.0") @DecimalMax("90.0") double latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0") double longitude,
            String amenities,
            @Valid List<CreateChargingPointRequest> chargingPoints
    ) {}

    public record UpdateStationStatusRequest(@NotNull StationStatus status) {}

    public record UpdateConnectorStatusRequest(@NotNull ConnectorStatus status, String reason) {}

    public record ConnectorView(
            UUID id,
            UUID chargingPointId,
            UUID stationId,
            String stationName,
            String code,
            ConnectorType connectorType,
            double maxPowerKw,
            int voltageV,
            int amperageA,
            BigDecimal pricePerKwh,
            String currency,
            ConnectorStatus status,
            Instant updatedAt
    ) {}

    public record ChargingPointView(
            UUID id,
            String code,
            String model,
            double maxTotalPowerKw,
            String firmwareVersion,
            boolean online,
            List<ConnectorView> connectors
    ) {}

    public record StationAvailabilitySummary(
            int totalConnectors,
            int availableConnectors,
            int reservedConnectors,
            int chargingConnectors,
            int faultedOrOfflineConnectors
    ) {}

    public record StationView(
            UUID id,
            String name,
            String operatorName,
            String address,
            String city,
            String country,
            double latitude,
            double longitude,
            StationStatus status,
            String source,
            Long externalOcmId,
            String amenities,
            Instant createdAt,
            Instant updatedAt,
            Double distanceKm,
            StationAvailabilitySummary availability,
            List<ChargingPointView> chargingPoints
    ) {}

    public record OcmImportRequest(
            @DecimalMin("-90.0") @DecimalMax("90.0") double latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0") double longitude,
            @Min(1) @Max(200) int distanceKm,
            @Min(1) @Max(50) int maxResults
    ) {}

    public record OcmImportResult(
            String provider,
            boolean liveApiUsed,
            int importedCount,
            int skippedExistingCount,
            List<StationView> stations
    ) {}
}
