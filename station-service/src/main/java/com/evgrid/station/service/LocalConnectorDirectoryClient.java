package com.evgrid.station.service;

import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.common.spi.ConnectorDirectoryClient;
import com.evgrid.common.spi.ConnectorSnapshot;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class LocalConnectorDirectoryClient implements ConnectorDirectoryClient {

    private final StationManagementService stationManagementService;

    public LocalConnectorDirectoryClient(StationManagementService stationManagementService) {
        this.stationManagementService = stationManagementService;
    }

    @Override
    public ConnectorSnapshot getConnector(UUID connectorId) {
        return stationManagementService.getConnectorSnapshot(connectorId);
    }

    @Override
    public ConnectorSnapshot updateConnectorStatus(UUID connectorId, ConnectorStatus newStatus, String reason) {
        return stationManagementService.updateConnectorStatus(connectorId, newStatus, reason);
    }
}
