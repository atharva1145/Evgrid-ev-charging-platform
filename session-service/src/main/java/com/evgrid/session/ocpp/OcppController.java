package com.evgrid.session.ocpp;

import com.evgrid.session.ocpp.OcppProcessorService.OcppFrameLog;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ocpp")
@CrossOrigin(origins = "*")
public class OcppController {

    private final OcppProcessorService ocppProcessor;
    private final ObjectMapper objectMapper;

    public OcppController(OcppProcessorService ocppProcessor, ObjectMapper objectMapper) {
        this.ocppProcessor = ocppProcessor;
        this.objectMapper = objectMapper;
    }

    public record OcppSimulateRequest(
            @NotBlank String chargePointCode,
            @NotBlank String action,
            Map<String, Object> payload
    ) {}

    @PostMapping("/frame")
    public Map<String, Object> simulateOcppFrame(@Valid @RequestBody OcppSimulateRequest request) throws Exception {
        String msgId = UUID.randomUUID().toString().substring(0, 8);
        String frame = objectMapper.writeValueAsString(List.of(
                2,
                msgId,
                request.action(),
                request.payload() != null ? request.payload() : Map.of()
        ));
        String response = ocppProcessor.processFrame(request.chargePointCode(), frame);
        return Map.of(
                "requestFrame", frame,
                "responseFrame", response
        );
    }

    @GetMapping("/logs")
    public List<OcppFrameLog> recentLogs() {
        return ocppProcessor.getRecentLogs();
    }
}
