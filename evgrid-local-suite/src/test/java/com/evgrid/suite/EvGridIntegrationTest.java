package com.evgrid.suite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.evgrid.booking.domain.Booking;
import com.evgrid.booking.dto.BookingDtos.BookingView;
import com.evgrid.booking.dto.BookingDtos.CreateBookingRequest;
import com.evgrid.booking.repository.BookingRepository;
import com.evgrid.booking.service.BookingManagementService;
import com.evgrid.common.exception.ConflictException;
import com.evgrid.common.model.BookingStatus;
import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.common.model.ConnectorType;
import com.evgrid.common.model.PaymentStatus;
import com.evgrid.common.model.SessionStatus;
import com.evgrid.common.outbox.OutboxEventRepository;
import com.evgrid.common.outbox.OutboxStatus;
import com.evgrid.common.security.JwtService;
import com.evgrid.notification.service.NotificationRelayService;
import com.evgrid.payment.dto.PaymentDtos.CapturePaymentRequest;
import com.evgrid.payment.dto.PaymentDtos.PaymentView;
import com.evgrid.payment.service.PaymentManagementService;
import com.evgrid.session.dto.SessionDtos.SessionView;
import com.evgrid.session.dto.SessionDtos.StartSessionRequest;
import com.evgrid.session.ocpp.OcppProcessorService;
import com.evgrid.session.service.SessionManagementService;
import com.evgrid.station.dto.StationDtos.CreateChargingPointRequest;
import com.evgrid.station.dto.StationDtos.CreateConnectorRequest;
import com.evgrid.station.dto.StationDtos.CreateStationRequest;
import com.evgrid.station.dto.StationDtos.StationView;
import com.evgrid.station.service.StationManagementService;
import com.evgrid.suite.analytics.OperatorAnalyticsController;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class EvGridIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private StationManagementService stationService;

    @Autowired
    private BookingManagementService bookingService;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private SessionManagementService sessionService;

    @Autowired
    private OcppProcessorService ocppProcessor;

    @Autowired
    private PaymentManagementService paymentService;

    @Autowired
    private NotificationRelayService notificationService;

    @Autowired
    private OutboxEventRepository outboxRepository;

    @Autowired
    private OperatorAnalyticsController analyticsController;

    private UUID createTestConnector() {
        StationView st = stationService.registerStation(new CreateStationRequest(
                "Test Plaza " + UUID.randomUUID().toString().substring(0, 5),
                "TestOps",
                "100 JM Road",
                "Pune, MH",
                "IN",
                18.5204,
                73.8567,
                "Wi-Fi",
                List.of(new CreateChargingPointRequest(
                        "CP-TEST-1",
                        "ABB 150",
                        150.0,
                        "OCPP-2.0.1",
                        List.of(new CreateConnectorRequest(
                                "C-1",
                                ConnectorType.CCS2,
                                150.0,
                                800,
                                200,
                                new BigDecimal("0.40"),
                                "USD"
                        ))
                ))
        ));
        return st.chargingPoints().get(0).connectors().get(0).id();
    }

    @Test
    void concurrentDoubleBookingPreventionAllowsStrictlyOneWinner() throws Exception {
        UUID connectorId = createTestConnector();
        Instant start = Instant.now().plus(2, ChronoUnit.HOURS);
        Instant end = start.plus(1, ChronoUnit.HOURS);

        int threads = 16;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final String user = "driver-" + i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                try {
                    bookingService.createBooking(new CreateBookingRequest(
                            connectorId,
                            user,
                            "EV-" + user,
                            start,
                            end,
                            false,
                            300
                    ));
                    successes.incrementAndGet();
                } catch (ConflictException ex) {
                    conflicts.incrementAndGet();
                }
                return null;
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        go.countDown();
        for (Future<?> f : futures) {
            f.get(10, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(threads - 1);
    }

    @Test
    void nonOverlappingSlotsOnSameConnectorBothSucceed() {
        UUID connectorId = createTestConnector();
        Instant slot1Start = Instant.now().plus(3, ChronoUnit.HOURS);
        Instant slot1End = slot1Start.plus(1, ChronoUnit.HOURS);
        Instant slot2Start = slot1End;
        Instant slot2End = slot2Start.plus(1, ChronoUnit.HOURS);

        BookingView b1 = bookingService.createBooking(new CreateBookingRequest(
                connectorId, "alice", "EV-001", slot1Start, slot1End, false, 300));
        BookingView b2 = bookingService.createBooking(new CreateBookingRequest(
                connectorId, "bob", "EV-002", slot2Start, slot2End, false, 300));

        assertThat(b1.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(b2.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void holdExpiryReleasesConnectorAndAllowsNextDriver() {
        UUID connectorId = createTestConnector();
        Instant start = Instant.now().plus(2, ChronoUnit.MINUTES);
        Instant end = start.plus(45, ChronoUnit.MINUTES);

        BookingView hold = bookingService.createBooking(new CreateBookingRequest(
                connectorId, "alice", "EV-HOLD", start, end, true, 60));
        assertThat(hold.status()).isEqualTo(BookingStatus.HOLD);
        assertThat(stationService.getConnectorSnapshot(connectorId).status()).isEqualTo(ConnectorStatus.RESERVED);

        Booking entity = bookingRepository.findById(hold.id()).orElseThrow();
        entity.setHoldExpiresAt(Instant.now().minusSeconds(5));
        bookingRepository.saveAndFlush(entity);

        int expiredCount = bookingService.expireOverdueHolds();
        assertThat(expiredCount).isGreaterThanOrEqualTo(1);
        assertThat(bookingService.getBooking(hold.id()).status()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(stationService.getConnectorSnapshot(connectorId).status()).isEqualTo(ConnectorStatus.AVAILABLE);

        BookingView nextBooking = bookingService.createBooking(new CreateBookingRequest(
                connectorId, "charlie", "EV-NEXT", start, end, false, 300));
        assertThat(nextBooking.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void endToEndBookingSessionTelemetryIdleFeeOcppOutboxAndAnalyticsWorkflow() {
        UUID connectorId = createTestConnector();
        Instant start = Instant.now().plus(1, ChronoUnit.MINUTES);
        Instant end = start.plus(1, ChronoUnit.HOURS);

        // 1. Acquire hold then confirm
        BookingView hold = bookingService.createBooking(new CreateBookingRequest(
                connectorId, "driver-e2e", "EV-999", start, end, true, 300));
        BookingView confirmed = bookingService.confirmHold(hold.id());
        assertThat(confirmed.status()).isEqualTo(BookingStatus.CONFIRMED);

        // 2. Start charging session from confirmed booking
        SessionView started = sessionService.startSession(new StartSessionRequest(
                confirmed.id(),
                connectorId,
                "driver-e2e",
                "Porsche Taycan",
                90.0,
                25.0,
                80.0
        ));
        assertThat(started.status()).isEqualTo(SessionStatus.CHARGING);
        assertThat(stationService.getConnectorSnapshot(connectorId).status()).isEqualTo(ConnectorStatus.CHARGING);

        // 3. Simulate telemetry ticks + OCPP MeterValues + idle overstay fee + pause/resume
        SessionView afterTick = sessionService.tickSession(started.id());
        assertThat(afterTick.energyDeliveredKwh()).isGreaterThan(0.0);

        String bootResp = ocppProcessor.processFrame("CP-TEST-1", "[2,\"m1\",\"BootNotification\",{\"model\":\"ABB 150\"}]");
        assertThat(bootResp).contains("Accepted");

        String meterResp = ocppProcessor.processFrame("CP-TEST-1", String.format(
                "[2,\"m2\",\"MeterValues\",{\"sessionId\":\"%s\",\"energyKwh\":12.5,\"powerKw\":140.0,\"socPercent\":42.0}]",
                started.id()));
        assertThat(meterResp).contains("true");

        SessionView withIdle = sessionService.simulateIdleMinutes(started.id(), 10);
        assertThat(withIdle.idleMinutes()).isEqualTo(10L);
        assertThat(withIdle.idleFeeAmount()).isEqualByComparingTo("2.50");

        SessionView paused = sessionService.pauseSession(started.id());
        assertThat(paused.status()).isEqualTo(SessionStatus.PAUSED);
        SessionView resumed = sessionService.resumeSession(started.id());
        assertThat(resumed.status()).isEqualTo(SessionStatus.CHARGING);

        // 4. Stop session -> outbox delivers SessionLifecycleEvent -> payment-service generates invoice with idle fee
        SessionView stopped = sessionService.stopSession(started.id());
        assertThat(stopped.status()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(stationService.getConnectorSnapshot(connectorId).status()).isEqualTo(ConnectorStatus.AVAILABLE);
        assertThat(bookingService.getBooking(confirmed.id()).status()).isEqualTo(BookingStatus.COMPLETED);

        List<PaymentView> invoices = paymentService.listPayments("driver-e2e");
        assertThat(invoices).isNotEmpty();
        PaymentView invoice = invoices.get(0);
        assertThat(invoice.status()).isEqualTo(PaymentStatus.PENDING);
        assertThat(invoice.idleMinutes()).isEqualTo(10L);
        assertThat(invoice.idleFee()).isEqualByComparingTo("2.50");

        // 5. Capture + verify Outbox published events + Analytics
        PaymentView failed = paymentService.capturePayment(invoice.id(), new CapturePaymentRequest("tok_decline"));
        assertThat(failed.status()).isEqualTo(PaymentStatus.FAILED);

        PaymentView captured = paymentService.capturePayment(invoice.id(), new CapturePaymentRequest("tok_visa_4242"));
        assertThat(captured.status()).isEqualTo(PaymentStatus.CAPTURED);

        var overview = analyticsController.getOverview();
        assertThat(overview.totalStations()).isGreaterThanOrEqualTo(5);
        assertThat(overview.totalCapturedRevenue()).isGreaterThan(BigDecimal.ZERO);
        assertThat(notificationService.recentNotifications("driver-e2e")).isNotEmpty();
        assertThat(outboxRepository.countByStatus(OutboxStatus.PUBLISHED)).isGreaterThan(0L);
    }

    @Test
    void jwtSecurityEnforcesRolesAndHaversineDistanceSearchWorks() throws Exception {
        String driverToken = jwtService.generateToken("ev-driver-1", "DRIVER");
        String operatorToken = jwtService.generateToken("operator-admin", "OPERATOR");

        // Public station discovery with Haversine distance sorting
        mockMvc.perform(get("/api/stations")
                        .param("lat", "18.5246")
                        .param("lng", "73.8478")
                        .param("radiusKm", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].distanceKm").isNumber());

        // Unauthenticated protected endpoints return 401
        mockMvc.perform(get("/api/bookings"))
                .andExpect(status().isUnauthorized());

        // Driver cannot access Operator-only analytics or outbox (403)
        mockMvc.perform(get("/api/analytics/overview")
                        .header("Authorization", "Bearer " + driverToken))
                .andExpect(status().isForbidden());

        // Driver can access bookings and issue tokens
        mockMvc.perform(get("/api/bookings")
                        .header("Authorization", "Bearer " + driverToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"cli-driver\",\"role\":\"DRIVER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        // Operator can access analytics and outbox (200)
        mockMvc.perform(get("/api/analytics/overview")
                        .header("Authorization", "Bearer " + operatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalStations").isNumber());

        mockMvc.perform(get("/api/outbox")
                        .header("Authorization", "Bearer " + operatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publishedCount").isNumber());
    }

    @Test
    void cancellingBookingFreesConnector() {
        UUID connectorId = createTestConnector();
        Instant start = Instant.now().plus(2, ChronoUnit.MINUTES);
        Instant end = start.plus(30, ChronoUnit.MINUTES);

        BookingView booking = bookingService.createBooking(new CreateBookingRequest(
                connectorId, "cancel-user", "EV-CNL", start, end, false, 300));
        assertThat(stationService.getConnectorSnapshot(connectorId).status()).isEqualTo(ConnectorStatus.RESERVED);

        BookingView cancelled = bookingService.cancelBooking(booking.id());
        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(stationService.getConnectorSnapshot(connectorId).status()).isEqualTo(ConnectorStatus.AVAILABLE);

        assertThatThrownBy(() -> bookingService.confirmHold(booking.id()))
                .isInstanceOf(ConflictException.class);
    }
}
