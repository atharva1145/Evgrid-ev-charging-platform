package com.evgrid.station.controller;

import com.evgrid.common.model.ConnectorType;
import com.evgrid.common.model.StationStatus;
import com.evgrid.common.spi.ConnectorSnapshot;
import com.evgrid.station.dto.StationDtos.*;
import com.evgrid.station.service.OpenChargeMapClient;
import com.evgrid.station.service.StationManagementService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@CrossOrigin(origins = "*")
public class StationController {

    private final StationManagementService stationService;
    private final OpenChargeMapClient openChargeMapClient;

    public StationController(StationManagementService stationService, OpenChargeMapClient openChargeMapClient) {
        this.stationService = stationService;
        this.openChargeMapClient = openChargeMapClient;
    }

    @PostMapping("/api/stations")
    @ResponseStatus(HttpStatus.CREATED)
    public StationView registerStation(@Valid @RequestBody CreateStationRequest request) {
        return stationService.registerStation(request);
    }

    @GetMapping("/api/stations")
    public List<StationView> listStations(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) StationStatus status,
            @RequestParam(required = false) ConnectorType connectorType,
            @RequestParam(required = false) Boolean availableOnly,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double radiusKm) {
        return stationService.listStations(q, status, connectorType, availableOnly, lat, lng, radiusKm);
    }

    @GetMapping("/api/stations/{stationId}")
    public StationView getStation(@PathVariable UUID stationId) {
        return stationService.getStation(stationId);
    }

    @GetMapping("/api/stations/{stationId}/availability")
    public StationAvailabilitySummary getStationAvailability(@PathVariable UUID stationId) {
        return stationService.getStationAvailability(stationId);
    }

    @PatchMapping("/api/stations/{stationId}/status")
    public StationView updateStationStatus(
            @PathVariable UUID stationId,
            @Valid @RequestBody UpdateStationStatusRequest request) {
        return stationService.updateStationStatus(stationId, request.status());
    }

    @PostMapping("/api/stations/{stationId}/charging-points")
    @ResponseStatus(HttpStatus.CREATED)
    public ChargingPointView addChargingPoint(
            @PathVariable UUID stationId,
            @Valid @RequestBody CreateChargingPointRequest request) {
        return stationService.addChargingPoint(stationId, request);
    }

    @PostMapping("/api/charging-points/{chargingPointId}/connectors")
    @ResponseStatus(HttpStatus.CREATED)
    public ConnectorView addConnector(
            @PathVariable UUID chargingPointId,
            @Valid @RequestBody CreateConnectorRequest request) {
        return stationService.addConnector(chargingPointId, request);
    }

    @GetMapping("/api/connectors/{connectorId}")
    public ConnectorSnapshot getConnector(@PathVariable UUID connectorId) {
        return stationService.getConnectorSnapshot(connectorId);
    }

    @PatchMapping("/api/connectors/{connectorId}/status")
    public ConnectorSnapshot updateConnectorStatus(
            @PathVariable UUID connectorId,
            @Valid @RequestBody UpdateConnectorStatusRequest request) {
        return stationService.updateConnectorStatus(connectorId, request.status(), request.reason());
    }

    @PostMapping("/api/stations/import/open-charge-map")
    public OcmImportResult importFromOpenChargeMap(@Valid @RequestBody OcmImportRequest request) {
        return openChargeMapClient.importNearLocation(request);
    }
}
