package com.evgrid.session.service;

import com.evgrid.common.events.KafkaTopics;
import com.evgrid.common.events.SessionLifecycleEvent;
import com.evgrid.common.events.TelemetryEvent;
import com.evgrid.common.exception.ConflictException;
import com.evgrid.common.exception.ResourceNotFoundException;
import com.evgrid.common.infra.EventPublisher;
import com.evgrid.common.model.BookingStatus;
import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.common.model.SessionStatus;
import com.evgrid.common.model.StationStatus;
import com.evgrid.common.spi.BookingDirectoryClient;
import com.evgrid.common.spi.BookingSnapshot;
import com.evgrid.common.spi.ConnectorDirectoryClient;
import com.evgrid.common.spi.ConnectorSnapshot;
import com.evgrid.session.domain.ChargingSession;
import com.evgrid.session.dto.SessionDtos.*;
import com.evgrid.session.repository.ChargingSessionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionManagementService {

    private final ChargingSessionRepository sessionRepository;
    private final ConnectorDirectoryClient connectorClient;
    private final BookingDirectoryClient bookingClient;
    private final EventPublisher eventPublisher;
    private final double simSecondsPerTick;
    private final BigDecimal idleFeePerMinute;

    public SessionManagementService(
            ChargingSessionRepository sessionRepository,
            ConnectorDirectoryClient connectorClient,
            BookingDirectoryClient bookingClient,
            EventPublisher eventPublisher,
            @Value("${evgrid.telemetry.sim-seconds-per-tick:45.0}") double simSecondsPerTick,
            @Value("${evgrid.telemetry.idle-fee-per-minute:0.25}") BigDecimal idleFeePerMinute) {
        this.sessionRepository = sessionRepository;
        this.connectorClient = connectorClient;
        this.bookingClient = bookingClient;
        this.eventPublisher = eventPublisher;
        this.simSecondsPerTick = simSecondsPerTick;
        this.idleFeePerMinute = idleFeePerMinute;
    }

    @Transactional
    public SessionView startSession(StartSessionRequest req) {
        UUID connectorId = req.connectorId();
        if (req.bookingId() != null) {
            BookingSnapshot booking = bookingClient.getBooking(req.bookingId());
            if (booking.status() != BookingStatus.CONFIRMED && booking.status() != BookingStatus.HOLD) {
                throw new ConflictException("INVALID_BOOKING_STATUS", "Booking must be CONFIRMED or HOLD to start session. Current: " + booking.status());
            }
            if (!booking.connectorId().equals(connectorId)) {
                throw new ConflictException("CONNECTOR_MISMATCH", "Booking belongs to a different connector.");
            }
            bookingClient.transitionBookingStatus(req.bookingId(), BookingStatus.ACTIVE);
        }

        ConnectorSnapshot connector = connectorClient.getConnector(connectorId);
        if (connector.stationStatus() != StationStatus.OPERATIONAL) {
            throw new ConflictException("STATION_UNAVAILABLE", "Station is currently " + connector.stationStatus());
        }
        if (connector.status() == ConnectorStatus.CHARGING || connector.status() == ConnectorStatus.FAULTED || connector.status() == ConnectorStatus.OFFLINE) {
            throw new ConflictException("CONNECTOR_BUSY", "Connector cannot start session in status " + connector.status());
        }
        if (req.bookingId() == null && connector.status() == ConnectorStatus.RESERVED) {
            throw new ConflictException("CONNECTOR_RESERVED", "Connector is reserved; provide the matching bookingId.");
        }

        connectorClient.updateConnectorStatus(connectorId, ConnectorStatus.CHARGING, "SESSION_STARTED");

        Instant now = Instant.now();
        double initialSoc = req.initialSocPercent() != null ? req.initialSocPercent() : 22.0;
        double targetSoc = req.targetSocPercent() != null ? req.targetSocPercent() : 85.0;
        double batteryKwh = req.batteryCapacityKwh() != null ? req.batteryCapacityKwh() : 75.0;
        double maxPower = connector.maxPowerKw();
        double voltage = maxPower >= 100.0 ? 780.0 : 400.0;
        double initialPower = computeTaperedPower(maxPower, initialSoc);
        double currentA = (initialPower * 1000.0) / voltage;

        ChargingSession session = new ChargingSession();
        session.setBookingId(req.bookingId());
        session.setStationId(connector.stationId());
        session.setStationName(connector.stationName());
        session.setConnectorId(connector.connectorId());
        session.setConnectorCode(connector.connectorCode());
        session.setConnectorType(connector.connectorType());
        session.setUserId(req.userId());
        session.setVehicleModel(req.vehicleModel() != null && !req.vehicleModel().isBlank() ? req.vehicleModel() : "EV Sedan 75kWh");
        session.setStatus(SessionStatus.CHARGING);
        session.setMaxPowerKw(maxPower);
        session.setCurrentPowerKw(round2(initialPower));
        session.setVoltageV(voltage);
        session.setCurrentA(round2(currentA));
        session.setEnergyDeliveredKwh(0.0);
        session.setBatteryCapacityKwh(batteryKwh);
        session.setInitialSocPercent(initialSoc);
        session.setSocPercent(initialSoc);
        session.setTargetSocPercent(Math.max(targetSoc, initialSoc + 5.0));
        session.setBatteryTempC(28.5);
        session.setPricePerKwh(connector.pricePerKwh());
        session.setRunningCost(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        session.setIdleMinutes(0L);
        session.setIdleFeePerMinute(idleFeePerMinute);
        session.setIdleFeeAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        session.setCurrency(connector.currency());
        session.setStartedAt(now);
        session.setLastTelemetryAt(now);

        ChargingSession saved = sessionRepository.save(session);
        publishLifecycleEvent(saved);
        publishTelemetryEvent(saved);
        return toView(saved);
    }

    @Transactional
    public SessionView pauseSession(UUID sessionId) {
        ChargingSession session = findForUpdateOrThrow(sessionId);
        if (session.getStatus() != SessionStatus.CHARGING) {
            throw new ConflictException("INVALID_STATE", "Only CHARGING sessions can be paused.");
        }
        session.setStatus(SessionStatus.PAUSED);
        session.setCurrentPowerKw(0.0);
        session.setCurrentA(0.0);
        session.setLastTelemetryAt(Instant.now());
        ChargingSession saved = sessionRepository.save(session);
        publishTelemetryEvent(saved);
        return toView(saved);
    }

    @Transactional
    public SessionView resumeSession(UUID sessionId) {
        ChargingSession session = findForUpdateOrThrow(sessionId);
        if (session.getStatus() != SessionStatus.PAUSED) {
            throw new ConflictException("INVALID_STATE", "Only PAUSED sessions can be resumed.");
        }
        session.setStatus(SessionStatus.CHARGING);
        double power = computeTaperedPower(session.getMaxPowerKw(), session.getSocPercent());
        session.setCurrentPowerKw(round2(power));
        session.setCurrentA(round2((power * 1000.0) / session.getVoltageV()));
        session.setLastTelemetryAt(Instant.now());
        ChargingSession saved = sessionRepository.save(session);
        publishTelemetryEvent(saved);
        return toView(saved);
    }

    @Transactional
    public SessionView stopSession(UUID sessionId) {
        ChargingSession session = findForUpdateOrThrow(sessionId);
        if (session.getStatus() == SessionStatus.COMPLETED || session.getStatus() == SessionStatus.ABORTED) {
            return toView(session);
        }
        return toView(completeSessionInternal(session, SessionStatus.COMPLETED));
    }

    @Transactional
    public SessionView tickSession(UUID sessionId) {
        ChargingSession session = findForUpdateOrThrow(sessionId);
        if (session.getStatus() != SessionStatus.CHARGING) {
            return toView(session);
        }
        return toView(advanceTelemetry(session));
    }

    @Transactional
    public SessionView simulateIdleMinutes(UUID sessionId, long minutes) {
        ChargingSession session = findForUpdateOrThrow(sessionId);
        if (session.getStatus() == SessionStatus.COMPLETED || session.getStatus() == SessionStatus.ABORTED) {
            throw new ConflictException("SESSION_ENDED", "Cannot accumulate idle minutes on an ended session.");
        }
        long added = Math.max(1L, minutes);
        session.setIdleMinutes(session.getIdleMinutes() + added);
        BigDecimal fee = session.getIdleFeePerMinute()
                .multiply(BigDecimal.valueOf(session.getIdleMinutes()))
                .setScale(2, RoundingMode.HALF_UP);
        session.setIdleFeeAmount(fee);
        session.setLastTelemetryAt(Instant.now());
        ChargingSession saved = sessionRepository.save(session);
        publishTelemetryEvent(saved);
        return toView(saved);
    }

    @Transactional
    public SessionView applyOcppMeterValue(UUID sessionId, double energyDeliveredKwh, Double powerKw, Double socPercent) {
        ChargingSession session = findForUpdateOrThrow(sessionId);
        if (session.getStatus() == SessionStatus.COMPLETED || session.getStatus() == SessionStatus.ABORTED) {
            throw new ConflictException("SESSION_ENDED", "Cannot apply OCPP MeterValues to ended session.");
        }
        if (energyDeliveredKwh >= session.getEnergyDeliveredKwh()) {
            session.setEnergyDeliveredKwh(round3(energyDeliveredKwh));
        }
        if (powerKw != null && powerKw >= 0) {
            session.setCurrentPowerKw(round2(powerKw));
            session.setCurrentA(round2((powerKw * 1000.0) / session.getVoltageV()));
        }
        if (socPercent != null) {
            session.setSocPercent(round2(Math.min(100.0, Math.max(0.0, socPercent))));
        }
        session.setRunningCost(session.getPricePerKwh()
                .multiply(BigDecimal.valueOf(session.getEnergyDeliveredKwh()))
                .setScale(2, RoundingMode.HALF_UP));
        session.setLastTelemetryAt(Instant.now());
        ChargingSession saved = sessionRepository.save(session);
        publishTelemetryEvent(saved);
        return toView(saved);
    }

    @Transactional
    public void advanceAllActiveSessions() {
        List<ChargingSession> active = sessionRepository.findByStatusForUpdate(SessionStatus.CHARGING);
        for (ChargingSession session : active) {
            advanceTelemetry(session);
        }
    }

    @Transactional(readOnly = true)
    public List<SessionView> listSessions(String userId) {
        List<ChargingSession> items = (userId != null && !userId.isBlank())
                ? sessionRepository.findByUserIdOrderByStartedAtDesc(userId)
                : sessionRepository.findAllByOrderByStartedAtDesc();
        return items.stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public SessionView getSession(UUID sessionId) {
        return toView(findOrThrow(sessionId));
    }

    @Transactional(readOnly = true)
    public SessionAnalyticsSummary getAnalyticsSummary() {
        List<ChargingSession> all = sessionRepository.findAll();
        long active = all.stream().filter(s -> s.getStatus() == SessionStatus.CHARGING).count();
        long paused = all.stream().filter(s -> s.getStatus() == SessionStatus.PAUSED).count();
        long completed = all.stream().filter(s -> s.getStatus() == SessionStatus.COMPLETED).count();
        double totalKwh = all.stream().mapToDouble(ChargingSession::getEnergyDeliveredKwh).sum();
        double avgKwh = all.isEmpty() ? 0.0 : totalKwh / all.size();

        Map<UUID, List<ChargingSession>> byStation = all.stream()
                .collect(Collectors.groupingBy(ChargingSession::getStationId));

        List<StationEnergyStat> breakdown = byStation.entrySet().stream()
                .map(entry -> {
                    List<ChargingSession> list = entry.getValue();
                    String name = list.get(0).getStationName();
                    double kwh = list.stream().mapToDouble(ChargingSession::getEnergyDeliveredKwh).sum();
                    return new StationEnergyStat(entry.getKey(), name, list.size(), round2(kwh));
                })
                .sorted(Comparator.comparingDouble(StationEnergyStat::totalEnergyKwh).reversed())
                .toList();

        return new SessionAnalyticsSummary(
                all.size(),
                active,
                paused,
                completed,
                round2(totalKwh),
                round2(avgKwh),
                breakdown
        );
    }

    private ChargingSession advanceTelemetry(ChargingSession session) {
        Instant now = Instant.now();
        double power = computeTaperedPower(session.getMaxPowerKw(), session.getSocPercent());
        double deltaKwh = power * (simSecondsPerTick / 3600.0);
        double maxRemainingKwh = Math.max(0.0, ((session.getTargetSocPercent() - session.getSocPercent()) / 100.0) * session.getBatteryCapacityKwh());

        boolean reachedTarget = false;
        if (deltaKwh >= maxRemainingKwh) {
            deltaKwh = maxRemainingKwh;
            reachedTarget = true;
        }

        double totalKwh = round3(session.getEnergyDeliveredKwh() + deltaKwh);
        double newSoc = Math.min(session.getTargetSocPercent(),
                session.getSocPercent() + (deltaKwh / session.getBatteryCapacityKwh()) * 100.0);
        double temp = Math.min(44.0, session.getBatteryTempC() + (power > 100 ? 0.35 : 0.12));

        session.setCurrentPowerKw(round2(power));
        session.setCurrentA(round2((power * 1000.0) / session.getVoltageV()));
        session.setEnergyDeliveredKwh(totalKwh);
        session.setSocPercent(round2(newSoc));
        session.setBatteryTempC(round2(temp));
        session.setRunningCost(session.getPricePerKwh()
                .multiply(BigDecimal.valueOf(totalKwh))
                .setScale(2, RoundingMode.HALF_UP));
        session.setLastTelemetryAt(now);

        if (reachedTarget) {
            return completeSessionInternal(session, SessionStatus.COMPLETED);
        }

        ChargingSession saved = sessionRepository.save(session);
        publishTelemetryEvent(saved);
        return saved;
    }

    private ChargingSession completeSessionInternal(ChargingSession session, SessionStatus finalStatus) {
        Instant now = Instant.now();
        session.setStatus(finalStatus);
        session.setCurrentPowerKw(0.0);
        session.setCurrentA(0.0);
        session.setEndedAt(now);
        session.setLastTelemetryAt(now);
        ChargingSession saved = sessionRepository.save(session);

        try {
            connectorClient.updateConnectorStatus(saved.getConnectorId(), ConnectorStatus.AVAILABLE, "SESSION_" + finalStatus.name());
        } catch (Exception ignored) {
            // Best effort sync
        }

        if (saved.getBookingId() != null) {
            try {
                bookingClient.transitionBookingStatus(saved.getBookingId(), BookingStatus.COMPLETED);
            } catch (Exception ignored) {
                // Best effort sync
            }
        }

        publishTelemetryEvent(saved);
        publishLifecycleEvent(saved);
        return saved;
    }

    private double computeTaperedPower(double maxPowerKw, double socPercent) {
        if (socPercent < 60.0) {
            return maxPowerKw * 0.96;
        }
        if (socPercent < 80.0) {
            return maxPowerKw * 0.72;
        }
        return Math.max(11.0, maxPowerKw * 0.35);
    }

    private void publishTelemetryEvent(ChargingSession s) {
        eventPublisher.publish(
                KafkaTopics.SESSION_TELEMETRY,
                s.getId().toString(),
                new TelemetryEvent(
                        s.getId(),
                        s.getStationId(),
                        s.getConnectorId(),
                        s.getUserId(),
                        s.getStatus(),
                        s.getCurrentPowerKw(),
                        s.getVoltageV(),
                        s.getCurrentA(),
                        s.getEnergyDeliveredKwh(),
                        s.getSocPercent(),
                        s.getBatteryTempC(),
                        s.getRunningCost(),
                        Instant.now()
                )
        );
    }

    private void publishLifecycleEvent(ChargingSession s) {
        long duration = Duration.between(s.getStartedAt(), s.getEndedAt() != null ? s.getEndedAt() : Instant.now()).toSeconds();
        BigDecimal totalWithIdle = s.getRunningCost().add(s.getIdleFeeAmount()).setScale(2, RoundingMode.HALF_UP);
        eventPublisher.publish(
                KafkaTopics.SESSION_EVENTS,
                s.getId().toString(),
                new SessionLifecycleEvent(
                        s.getId(),
                        s.getBookingId(),
                        s.getStationId(),
                        s.getConnectorId(),
                        s.getUserId(),
                        s.getStatus(),
                        s.getEnergyDeliveredKwh(),
                        Math.max(1L, duration),
                        s.getIdleMinutes(),
                        s.getIdleFeeAmount(),
                        s.getPricePerKwh(),
                        totalWithIdle,
                        s.getCurrency(),
                        Instant.now()
                )
        );
    }

    private ChargingSession findOrThrow(UUID sessionId) {
        return sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Charging session not found: " + sessionId));
    }

    private ChargingSession findForUpdateOrThrow(UUID sessionId) {
        return sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Charging session not found: " + sessionId));
    }

    private SessionView toView(ChargingSession s) {
        Instant end = s.getEndedAt() != null ? s.getEndedAt() : Instant.now();
        long durationSeconds = Math.max(0L, Duration.between(s.getStartedAt(), end).toSeconds());
        return new SessionView(
                s.getId(),
                s.getBookingId(),
                s.getStationId(),
                s.getStationName(),
                s.getConnectorId(),
                s.getConnectorCode(),
                s.getConnectorType(),
                s.getUserId(),
                s.getVehicleModel(),
                s.getStatus(),
                s.getMaxPowerKw(),
                s.getCurrentPowerKw(),
                s.getVoltageV(),
                s.getCurrentA(),
                s.getEnergyDeliveredKwh(),
                s.getBatteryCapacityKwh(),
                s.getInitialSocPercent(),
                s.getSocPercent(),
                s.getTargetSocPercent(),
                s.getBatteryTempC(),
                s.getPricePerKwh(),
                s.getRunningCost(),
                s.getIdleMinutes(),
                s.getIdleFeePerMinute(),
                s.getIdleFeeAmount(),
                s.getCurrency(),
                s.getStartedAt(),
                s.getEndedAt(),
                s.getLastTelemetryAt(),
                durationSeconds
        );
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
