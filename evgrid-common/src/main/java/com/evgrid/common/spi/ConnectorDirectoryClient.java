package com.evgrid.common.spi;

import com.evgrid.common.model.ConnectorStatus;
import java.util.UUID;

public interface ConnectorDirectoryClient {
    ConnectorSnapshot getConnector(UUID connectorId);

    ConnectorSnapshot updateConnectorStatus(UUID connectorId, ConnectorStatus newStatus, String reason);
}
