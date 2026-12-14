package com.evgrid.session.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TelemetrySimulatorScheduler {

    private final SessionManagementService sessionService;

    public TelemetrySimulatorScheduler(SessionManagementService sessionService) {
        this.sessionService = sessionService;
    }

    @Scheduled(fixedDelay = 2000)
    public void simulateTelemetryTick() {
        sessionService.advanceAllActiveSessions();
    }
}
