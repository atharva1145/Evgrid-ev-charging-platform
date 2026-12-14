package com.evgrid.suite.analytics;

import com.evgrid.booking.dto.BookingDtos.BookingView;
import com.evgrid.booking.service.BookingManagementService;
import com.evgrid.common.model.BookingStatus;
import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.common.model.StationStatus;
import com.evgrid.payment.dto.PaymentDtos.PaymentAnalyticsSummary;
import com.evgrid.payment.service.PaymentManagementService;
import com.evgrid.session.dto.SessionDtos.SessionAnalyticsSummary;
import com.evgrid.session.service.SessionManagementService;
import com.evgrid.station.dto.StationDtos.StationView;
import com.evgrid.station.service.StationManagementService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
@CrossOrigin(origins = "*")
public class OperatorAnalyticsController {

    private final StationManagementService stationService;
    private final BookingManagementService bookingService;
    private final SessionManagementService sessionService;
    private final PaymentManagementService paymentService;

    public OperatorAnalyticsController(
            StationManagementService stationService,
            BookingManagementService bookingService,
            SessionManagementService sessionService,
            PaymentManagementService paymentService) {
        this.stationService = stationService;
        this.bookingService = bookingService;
        this.sessionService = sessionService;
        this.paymentService = paymentService;
    }

    public record OperatorAnalyticsOverview(
            int totalStations,
            int operationalStations,
            int maintenanceStations,
            int totalConnectors,
            int availableConnectors,
            int reservedConnectors,
            int chargingConnectors,
            double utilizationPercent,
            int totalBookings,
            Map<BookingStatus, Long> bookingsByStatus,
            double cancellationOrExpiryRatePercent,
            SessionAnalyticsSummary sessions,
            PaymentAnalyticsSummary payments,
            BigDecimal totalCapturedRevenue
    ) {}

    @GetMapping("/overview")
    public OperatorAnalyticsOverview getOverview() {
        List<StationView> stations = stationService.listStations(null, null, null, null);
        int operational = (int) stations.stream().filter(s -> s.status() == StationStatus.OPERATIONAL).count();
        int maintenance = (int) stations.stream().filter(s -> s.status() != StationStatus.OPERATIONAL).count();

        int totalConnectors = 0;
        int available = 0;
        int reserved = 0;
        int charging = 0;

        for (StationView s : stations) {
            for (var cp : s.chargingPoints()) {
                for (var c : cp.connectors()) {
                    totalConnectors++;
                    if (c.status() == ConnectorStatus.AVAILABLE) available++;
                    else if (c.status() == ConnectorStatus.RESERVED) reserved++;
                    else if (c.status() == ConnectorStatus.CHARGING) charging++;
                }
            }
        }

        double utilization = totalConnectors == 0
                ? 0.0
                : Math.round(((double) (reserved + charging) / totalConnectors) * 1000.0) / 10.0;

        List<BookingView> bookings = bookingService.listBookings(null, null);
        Map<BookingStatus, Long> byStatus = bookings.stream()
                .collect(Collectors.groupingBy(BookingView::status, Collectors.counting()));
        long dropped = byStatus.getOrDefault(BookingStatus.CANCELLED, 0L)
                + byStatus.getOrDefault(BookingStatus.EXPIRED, 0L);
        double dropRate = bookings.isEmpty()
                ? 0.0
                : Math.round(((double) dropped / bookings.size()) * 1000.0) / 10.0;

        SessionAnalyticsSummary sessionSummary = sessionService.getAnalyticsSummary();
        PaymentAnalyticsSummary paymentSummary = paymentService.getAnalyticsSummary();

        return new OperatorAnalyticsOverview(
                stations.size(),
                operational,
                maintenance,
                totalConnectors,
                available,
                reserved,
                charging,
                utilization,
                bookings.size(),
                byStatus,
                dropRate,
                sessionSummary,
                paymentSummary,
                paymentSummary.totalCapturedRevenue()
        );
    }
}
