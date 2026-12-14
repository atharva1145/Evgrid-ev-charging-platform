package com.evgrid.session.ocpp;

import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.common.spi.ConnectorDirectoryClient;
import com.evgrid.session.service.SessionManagementService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class OcppProcessorService {

    public record OcppFrameLog(
            Instant timestamp,
            String chargePointCode,
            String action,
            String messageId,
            String requestPayload,
            String responseFrame
    ) {}

    private final ObjectMapper objectMapper;
    private final ConnectorDirectoryClient connectorClient;
    private final SessionManagementService sessionService;
    private final Deque<OcppFrameLog> recentLogs = new ArrayDeque<>();

    public OcppProcessorService(
            ObjectMapper objectMapper,
            ConnectorDirectoryClient connectorClient,
            SessionManagementService sessionService) {
        this.objectMapper = objectMapper;
        this.connectorClient = connectorClient;
        this.sessionService = sessionService;
    }

    public String processFrame(String chargePointCode, String rawJsonFrame) {
        try {
            JsonNode root = objectMapper.readTree(rawJsonFrame);
            if (!root.isArray() || root.size() < 4) {
                return buildCallError("unknown", "FormatError", "Expected OCPP-J CALL array [2, msgId, action, payload]");
            }
            String messageId = root.get(1).asText("0");
            String action = root.get(2).asText("");
            JsonNode payload = root.get(3);

            ObjectNode responsePayload = objectMapper.createObjectNode();
            switch (action) {
                case "BootNotification" -> {
                    responsePayload.put("currentTime", Instant.now().toString());
                    responsePayload.put("interval", 30);
                    responsePayload.put("status", "Accepted");
                }
                case "Heartbeat" -> responsePayload.put("currentTime", Instant.now().toString());
                case "StatusNotification" -> {
                    String connStr = payload.path("connectorId").asText("");
                    String statusStr = payload.path("connectorStatus").asText("AVAILABLE").toUpperCase();
                    if (!connStr.isBlank()) {
                        try {
                            UUID connId = UUID.fromString(connStr);
                            ConnectorStatus target = ConnectorStatus.valueOf(statusStr);
                            connectorClient.updateConnectorStatus(connId, target, "OCPP_STATUS_NOTIFICATION");
                        } catch (Exception ignored) {
                            // Allow demo charge-point-only calls without UUID
                        }
                    }
                    responsePayload.put("acknowledged", true);
                }
                case "MeterValues" -> {
                    String sessStr = payload.path("sessionId").asText("");
                    if (!sessStr.isBlank()) {
                        UUID sessionId = UUID.fromString(sessStr);
                        double energyKwh = payload.path("energyKwh").asDouble(0.0);
                        Double powerKw = payload.has("powerKw") ? payload.get("powerKw").asDouble() : null;
                        Double socPercent = payload.has("socPercent") ? payload.get("socPercent").asDouble() : null;
                        sessionService.applyOcppMeterValue(sessionId, energyKwh, powerKw, socPercent);
                    }
                    responsePayload.put("accepted", true);
                }
                default -> {
                    return buildCallError(messageId, "NotSupported", "Unsupported OCPP action: " + action);
                }
            }

            ArrayNode callResult = objectMapper.createArrayNode();
            callResult.add(3);
            callResult.add(messageId);
            callResult.add(responsePayload);
            String responseJson = objectMapper.writeValueAsString(callResult);

            recordLog(new OcppFrameLog(
                    Instant.now(),
                    chargePointCode,
                    action,
                    messageId,
                    payload.toString(),
                    responseJson
            ));
            return responseJson;
        } catch (Exception ex) {
            return buildCallError("unknown", "InternalError", ex.getMessage());
        }
    }

    public synchronized List<OcppFrameLog> getRecentLogs() {
        return new ArrayList<>(recentLogs);
    }

    private synchronized void recordLog(OcppFrameLog logEntry) {
        recentLogs.addFirst(logEntry);
        while (recentLogs.size() > 40) {
            recentLogs.removeLast();
        }
    }

    private String buildCallError(String messageId, String code, String description) {
        try {
            ArrayNode err = objectMapper.createArrayNode();
            err.add(4);
            err.add(messageId);
            err.add(code);
            err.add(description != null ? description : "");
            err.add(objectMapper.createObjectNode());
            return objectMapper.writeValueAsString(err);
        } catch (Exception e) {
            return "[4,\"" + messageId + "\",\"InternalError\",\"Serialization failure\",{}]";
        }
    }
}
