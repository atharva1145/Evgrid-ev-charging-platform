package com.evgrid.station.service;

import com.evgrid.common.events.ConnectorStatusChangedEvent;
import com.evgrid.common.events.KafkaTopics;
import com.evgrid.common.exception.ResourceNotFoundException;
import com.evgrid.common.infra.EventPublisher;
import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.common.model.ConnectorType;
import com.evgrid.common.model.StationStatus;
import com.evgrid.common.spi.ConnectorSnapshot;
import com.evgrid.station.domain.ChargingPoint;
import com.evgrid.station.domain.ChargingStation;
import com.evgrid.station.domain.Connector;
import com.evgrid.station.dto.StationDtos.*;
import com.evgrid.station.repository.ChargingPointRepository;
import com.evgrid.station.repository.ChargingStationRepository;
import com.evgrid.station.repository.ConnectorRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StationManagementService {

    private final ChargingStationRepository stationRepository;
    private final ChargingPointRepository chargingPointRepository;
    private final ConnectorRepository connectorRepository;
    private final AvailabilityService availabilityService;
    private final EventPublisher eventPublisher;

    public StationManagementService(
            ChargingStationRepository stationRepository,
            ChargingPointRepository chargingPointRepository,
            ConnectorRepository connectorRepository,
            AvailabilityService availabilityService,
            EventPublisher eventPublisher) {
        this.stationRepository = stationRepository;
        this.chargingPointRepository = chargingPointRepository;
        this.connectorRepository = connectorRepository;
        this.availabilityService = availabilityService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public StationView registerStation(CreateStationRequest request) {
        return registerStationInternal(request, "OPERATOR", null);
    }

    @Transactional
    public StationView registerStationInternal(CreateStationRequest request, String source, Long externalOcmId) {
        ChargingStation station = new ChargingStation();
        station.setName(request.name());
        station.setOperatorName(request.operatorName());
        station.setAddress(request.address());
        station.setCity(request.city());
        station.setCountry(request.country());
        station.setLatitude(request.latitude());
        station.setLongitude(request.longitude());
        station.setAmenities(request.amenities());
        station.setStatus(StationStatus.OPERATIONAL);
        station.setSource(source);
        station.setExternalOcmId(externalOcmId);
        station.setCreatedAt(Instant.now());
        station.setUpdatedAt(Instant.now());

        if (request.chargingPoints() != null) {
            for (CreateChargingPointRequest cpReq : request.chargingPoints()) {
                ChargingPoint cp = buildChargingPoint(station, cpReq);
                station.getChargingPoints().add(cp);
            }
        }

        ChargingStation saved = stationRepository.save(station);
        return availabilityService.toViewAndCache(saved);
    }

    @Transactional(readOnly = true)
    public List<StationView> listStations(
            String query,
            StationStatus status,
            ConnectorType connectorType,
            Boolean availableOnly) {
        return listStations(query, status, connectorType, availableOnly, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<StationView> listStations(
            String query,
            StationStatus status,
            ConnectorType connectorType,
            Boolean availableOnly,
            Double lat,
            Double lng,
            Double radiusKm) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        boolean hasCoords = lat != null && lng != null;

        var stream = stationRepository.findAll().stream()
                .map(availabilityService::toViewAndCache)
                .filter(st -> q.isEmpty()
                        || st.name().toLowerCase(Locale.ROOT).contains(q)
                        || st.city().toLowerCase(Locale.ROOT).contains(q)
                        || st.address().toLowerCase(Locale.ROOT).contains(q)
                        || st.operatorName().toLowerCase(Locale.ROOT).contains(q))
                .filter(st -> status == null || st.status() == status)
                .filter(st -> connectorType == null || st.chargingPoints().stream()
                        .flatMap(cp -> cp.connectors().stream())
                        .anyMatch(c -> c.connectorType() == connectorType))
                .filter(st -> !Boolean.TRUE.equals(availableOnly)
                        || st.availability().availableConnectors() > 0)
                .map(st -> {
                    if (!hasCoords) {
                        return st;
                    }
                    double dist = haversineKm(lat, lng, st.latitude(), st.longitude());
                    return new StationView(
                            st.id(), st.name(), st.operatorName(), st.address(), st.city(), st.country(),
                            st.latitude(), st.longitude(), st.status(), st.source(), st.externalOcmId(),
                            st.amenities(), st.createdAt(), st.updatedAt(), dist, st.availability(), st.chargingPoints()
                    );
                })
                .filter(st -> !hasCoords || radiusKm == null || st.distanceKm() <= radiusKm);

        if (hasCoords) {
            return stream.sorted(Comparator.comparingDouble(StationView::distanceKm)).toList();
        }
        return stream.toList();
    }

    private static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return Math.round(r * c * 100.0) / 100.0;
    }

    @Transactional(readOnly = true)
    public StationView getStation(UUID stationId) {
        ChargingStation station = stationRepository.findById(stationId)
                .orElseThrow(() -> new ResourceNotFoundException("Station not found: " + stationId));
        return availabilityService.toViewAndCache(station);
    }

    @Transactional(readOnly = true)
    public StationAvailabilitySummary getStationAvailability(UUID stationId) {
        return availabilityService.getCachedSummary(stationId)
                .orElseGet(() -> getStation(stationId).availability());
    }

    @Transactional
    public StationView updateStationStatus(UUID stationId, StationStatus status) {
        ChargingStation station = stationRepository.findById(stationId)
                .orElseThrow(() -> new ResourceNotFoundException("Station not found: " + stationId));
        station.setStatus(status);
        station.setUpdatedAt(Instant.now());
        if (status == StationStatus.OFFLINE || status == StationStatus.MAINTENANCE) {
            for (ChargingPoint cp : station.getChargingPoints()) {
                cp.setOnline(status == StationStatus.OPERATIONAL);
                for (Connector c : cp.getConnectors()) {
                    if (c.getStatus() == ConnectorStatus.AVAILABLE) {
                        c.setStatus(ConnectorStatus.OFFLINE);
                        c.setUpdatedAt(Instant.now());
                    }
                }
            }
        } else {
            for (ChargingPoint cp : station.getChargingPoints()) {
                cp.setOnline(true);
                for (Connector c : cp.getConnectors()) {
                    if (c.getStatus() == ConnectorStatus.OFFLINE) {
                        c.setStatus(ConnectorStatus.AVAILABLE);
                        c.setUpdatedAt(Instant.now());
                    }
                }
            }
        }
        ChargingStation saved = stationRepository.save(station);
        return availabilityService.toViewAndCache(saved);
    }

    @Transactional
    public ChargingPointView addChargingPoint(UUID stationId, CreateChargingPointRequest request) {
        ChargingStation station = stationRepository.findById(stationId)
                .orElseThrow(() -> new ResourceNotFoundException("Station not found: " + stationId));
        ChargingPoint cp = buildChargingPoint(station, request);
        ChargingPoint saved = chargingPointRepository.save(cp);
        station.getChargingPoints().add(saved);
        station.setUpdatedAt(Instant.now());
        availabilityService.toViewAndCache(station);
        return availabilityService.toChargingPointView(station, saved);
    }

    @Transactional
    public ConnectorView addConnector(UUID chargingPointId, CreateConnectorRequest request) {
        ChargingPoint cp = chargingPointRepository.findById(chargingPointId)
                .orElseThrow(() -> new ResourceNotFoundException("Charging point not found: " + chargingPointId));
        Connector connector = buildConnector(cp, request);
        Connector saved = connectorRepository.save(connector);
        cp.getConnectors().add(saved);
        ChargingStation station = cp.getStation();
        station.setUpdatedAt(Instant.now());
        availabilityService.toViewAndCache(station);
        return availabilityService.toConnectorView(station, cp, saved);
    }

    @Transactional(readOnly = true)
    public ConnectorSnapshot getConnectorSnapshot(UUID connectorId) {
        Connector c = connectorRepository.findById(connectorId)
                .orElseThrow(() -> new ResourceNotFoundException("Connector not found: " + connectorId));
        ChargingPoint cp = c.getChargingPoint();
        ChargingStation st = cp.getStation();
        return new ConnectorSnapshot(
                c.getId(),
                cp.getId(),
                st.getId(),
                st.getName(),
                st.getStatus(),
                c.getCode(),
                c.getConnectorType(),
                c.getMaxPowerKw(),
                c.getPricePerKwh(),
                c.getCurrency(),
                c.getStatus()
        );
    }

    @Transactional
    public ConnectorSnapshot updateConnectorStatus(UUID connectorId, ConnectorStatus newStatus, String reason) {
        Connector c = connectorRepository.findByIdForUpdate(connectorId)
                .orElseThrow(() -> new ResourceNotFoundException("Connector not found: " + connectorId));
        ConnectorStatus previous = c.getStatus();
        c.setStatus(newStatus);
        c.setUpdatedAt(Instant.now());
        connectorRepository.save(c);

        ChargingPoint cp = c.getChargingPoint();
        ChargingStation station = cp.getStation();
        station.setUpdatedAt(Instant.now());
        availabilityService.toViewAndCache(station);

        if (previous != newStatus) {
            eventPublisher.publish(
                    KafkaTopics.STATION_EVENTS,
                    station.getId().toString(),
                    new ConnectorStatusChangedEvent(
                            station.getId(),
                            station.getName(),
                            cp.getId(),
                            c.getId(),
                            previous,
                            newStatus,
                            reason != null ? reason : "STATUS_UPDATE",
                            Instant.now()
                    )
            );
        }

        return new ConnectorSnapshot(
                c.getId(),
                cp.getId(),
                station.getId(),
                station.getName(),
                station.getStatus(),
                c.getCode(),
                c.getConnectorType(),
                c.getMaxPowerKw(),
                c.getPricePerKwh(),
                c.getCurrency(),
                c.getStatus()
        );
    }

    private ChargingPoint buildChargingPoint(ChargingStation station, CreateChargingPointRequest req) {
        ChargingPoint cp = new ChargingPoint();
        cp.setStation(station);
        cp.setCode(req.code());
        cp.setModel(req.model());
        cp.setMaxTotalPowerKw(req.maxTotalPowerKw());
        cp.setFirmwareVersion(req.firmwareVersion() != null ? req.firmwareVersion() : "OCPP-2.0.1");
        cp.setOnline(true);
        if (req.connectors() != null) {
            for (CreateConnectorRequest cReq : req.connectors()) {
                cp.getConnectors().add(buildConnector(cp, cReq));
            }
        }
        return cp;
    }

    private Connector buildConnector(ChargingPoint cp, CreateConnectorRequest req) {
        Connector c = new Connector();
        c.setChargingPoint(cp);
        c.setCode(req.code());
        c.setConnectorType(req.connectorType());
        c.setMaxPowerKw(req.maxPowerKw());
        c.setVoltageV(req.voltageV() > 0 ? req.voltageV() : 400);
        c.setAmperageA(req.amperageA() > 0 ? req.amperageA() : 250);
        c.setPricePerKwh(req.pricePerKwh());
        c.setCurrency(req.currency() != null && !req.currency().isBlank() ? req.currency() : "USD");
        c.setStatus(ConnectorStatus.AVAILABLE);
        c.setUpdatedAt(Instant.now());
        return c;
    }
}
