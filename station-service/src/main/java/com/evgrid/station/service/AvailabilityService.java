package com.evgrid.station.service;

import com.evgrid.common.infra.AvailabilityCache;
import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.station.domain.ChargingPoint;
import com.evgrid.station.domain.ChargingStation;
import com.evgrid.station.domain.Connector;
import com.evgrid.station.dto.StationDtos.ChargingPointView;
import com.evgrid.station.dto.StationDtos.ConnectorView;
import com.evgrid.station.dto.StationDtos.StationAvailabilitySummary;
import com.evgrid.station.dto.StationDtos.StationView;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AvailabilityService {

    private static final Logger log = LoggerFactory.getLogger(AvailabilityService.class);
    private static final String CACHE_PREFIX = "evgrid:availability:station:";

    private final AvailabilityCache availabilityCache;
    private final ObjectMapper objectMapper;

    public AvailabilityService(AvailabilityCache availabilityCache, ObjectMapper objectMapper) {
        this.availabilityCache = availabilityCache;
        this.objectMapper = objectMapper;
    }

    public StationView toViewAndCache(ChargingStation station) {
        StationView view = toView(station);
        try {
            availabilityCache.put(CACHE_PREFIX + station.getId(), objectMapper.writeValueAsString(view.availability()));
        } catch (JsonProcessingException e) {
            log.warn("Unable to serialize availability cache for station {}", station.getId());
        }
        return view;
    }

    public Optional<StationAvailabilitySummary> getCachedSummary(UUID stationId) {
        return availabilityCache.get(CACHE_PREFIX + stationId)
                .flatMap(json -> {
                    try {
                        return Optional.of(objectMapper.readValue(json, StationAvailabilitySummary.class));
                    } catch (JsonProcessingException e) {
                        return Optional.empty();
                    }
                });
    }

    public StationView toView(ChargingStation station) {
        List<ChargingPointView> cpViews = station.getChargingPoints().stream()
                .map(cp -> toChargingPointView(station, cp))
                .toList();

        int total = 0;
        int available = 0;
        int reserved = 0;
        int charging = 0;
        int unavailable = 0;

        for (ChargingPoint cp : station.getChargingPoints()) {
            for (Connector c : cp.getConnectors()) {
                total++;
                switch (c.getStatus()) {
                    case AVAILABLE -> available++;
                    case RESERVED -> reserved++;
                    case CHARGING -> charging++;
                    case FAULTED, OFFLINE -> unavailable++;
                }
            }
        }

        return new StationView(
                station.getId(),
                station.getName(),
                station.getOperatorName(),
                station.getAddress(),
                station.getCity(),
                station.getCountry(),
                station.getLatitude(),
                station.getLongitude(),
                station.getStatus(),
                station.getSource(),
                station.getExternalOcmId(),
                station.getAmenities(),
                station.getCreatedAt(),
                station.getUpdatedAt(),
                null,
                new StationAvailabilitySummary(total, available, reserved, charging, unavailable),
                cpViews
        );
    }

    public ChargingPointView toChargingPointView(ChargingStation station, ChargingPoint cp) {
        List<ConnectorView> connectorViews = cp.getConnectors().stream()
                .map(c -> toConnectorView(station, cp, c))
                .toList();
        return new ChargingPointView(
                cp.getId(),
                cp.getCode(),
                cp.getModel(),
                cp.getMaxTotalPowerKw(),
                cp.getFirmwareVersion(),
                cp.isOnline(),
                connectorViews
        );
    }

    public ConnectorView toConnectorView(ChargingStation station, ChargingPoint cp, Connector c) {
        return new ConnectorView(
                c.getId(),
                cp.getId(),
                station.getId(),
                station.getName(),
                c.getCode(),
                c.getConnectorType(),
                c.getMaxPowerKw(),
                c.getVoltageV(),
                c.getAmperageA(),
                c.getPricePerKwh(),
                c.getCurrency(),
                c.getStatus(),
                c.getUpdatedAt()
        );
    }
}
