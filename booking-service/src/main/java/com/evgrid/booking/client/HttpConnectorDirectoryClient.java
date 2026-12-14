package com.evgrid.booking.client;

import com.evgrid.common.exception.ApiException;
import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.common.security.JwtService;
import com.evgrid.common.spi.ConnectorDirectoryClient;
import com.evgrid.common.spi.ConnectorSnapshot;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnMissingBean(ConnectorDirectoryClient.class)
public class HttpConnectorDirectoryClient implements ConnectorDirectoryClient {

    private final RestClient restClient;
    private final JwtService jwtService;

    public HttpConnectorDirectoryClient(
            @Value("${evgrid.station-service.url:http://localhost:8081}") String baseUrl,
            JwtService jwtService) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.jwtService = jwtService;
    }

    @Override
    @CircuitBreaker(name = "stationService", fallbackMethod = "getConnectorFallback")
    @Retry(name = "stationService")
    public ConnectorSnapshot getConnector(UUID connectorId) {
        return restClient.get()
                .uri("/api/connectors/{id}", connectorId)
                .header("Authorization", internalAuthHeader())
                .retrieve()
                .body(ConnectorSnapshot.class);
    }

    @Override
    @CircuitBreaker(name = "stationService", fallbackMethod = "updateConnectorFallback")
    @Retry(name = "stationService")
    public ConnectorSnapshot updateConnectorStatus(UUID connectorId, ConnectorStatus newStatus, String reason) {
        return restClient.patch()
                .uri("/api/connectors/{id}/status", connectorId)
                .header("Authorization", internalAuthHeader())
                .body(Map.of("status", newStatus.name(), "reason", reason != null ? reason : "BOOKING_SYNC"))
                .retrieve()
                .body(ConnectorSnapshot.class);
    }

    private String internalAuthHeader() {
        return "Bearer " + jwtService.generateToken("booking-service", "OPERATOR");
    }

    @SuppressWarnings("unused")
    private ConnectorSnapshot getConnectorFallback(UUID connectorId, Throwable ex) {
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "STATION_SERVICE_UNAVAILABLE",
                "Station service unavailable while looking up connector " + connectorId + ": " + ex.getMessage());
    }

    @SuppressWarnings("unused")
    private ConnectorSnapshot updateConnectorFallback(UUID connectorId, ConnectorStatus newStatus, String reason, Throwable ex) {
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "STATION_SERVICE_UNAVAILABLE",
                "Station service unavailable while updating connector " + connectorId + ": " + ex.getMessage());
    }
}
