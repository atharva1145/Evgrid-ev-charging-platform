package com.evgrid.session.controller;

import com.evgrid.session.dto.SessionDtos.*;
import com.evgrid.session.service.SessionManagementService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sessions")
@CrossOrigin(origins = "*")
public class SessionController {

    private final SessionManagementService sessionService;

    public SessionController(SessionManagementService sessionService) {
        this.sessionService = sessionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionView startSession(@Valid @RequestBody StartSessionRequest request) {
        return sessionService.startSession(request);
    }

    @GetMapping
    public List<SessionView> listSessions(@RequestParam(required = false) String userId) {
        return sessionService.listSessions(userId);
    }

    @GetMapping("/{sessionId}")
    public SessionView getSession(@PathVariable UUID sessionId) {
        return sessionService.getSession(sessionId);
    }

    @PostMapping("/{sessionId}/pause")
    public SessionView pauseSession(@PathVariable UUID sessionId) {
        return sessionService.pauseSession(sessionId);
    }

    @PostMapping("/{sessionId}/resume")
    public SessionView resumeSession(@PathVariable UUID sessionId) {
        return sessionService.resumeSession(sessionId);
    }

    @PostMapping("/{sessionId}/stop")
    public SessionView stopSession(@PathVariable UUID sessionId) {
        return sessionService.stopSession(sessionId);
    }

    @PostMapping("/{sessionId}/tick")
    public SessionView tickSession(@PathVariable UUID sessionId) {
        return sessionService.tickSession(sessionId);
    }

    @PostMapping("/{sessionId}/idle")
    public SessionView simulateIdle(
            @PathVariable UUID sessionId,
            @RequestParam(defaultValue = "5") long minutes) {
        return sessionService.simulateIdleMinutes(sessionId, minutes);
    }

    @GetMapping("/analytics/summary")
    public SessionAnalyticsSummary getAnalyticsSummary() {
        return sessionService.getAnalyticsSummary();
    }
}
