package com.evgrid.common.spi;

import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.common.model.ConnectorType;
import com.evgrid.common.model.StationStatus;
import java.math.BigDecimal;
import java.util.UUID;

public record ConnectorSnapshot(
        UUID connectorId,
        UUID chargingPointId,
        UUID stationId,
        String stationName,
        StationStatus stationStatus,
        String connectorCode,
        ConnectorType connectorType,
        double maxPowerKw,
        BigDecimal pricePerKwh,
        String currency,
        ConnectorStatus status
) {}
