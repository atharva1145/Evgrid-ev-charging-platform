package com.evgrid.session.client;

import com.evgrid.common.exception.ApiException;
import com.evgrid.common.model.BookingStatus;
import com.evgrid.common.security.JwtService;
import com.evgrid.common.spi.BookingDirectoryClient;
import com.evgrid.common.spi.BookingSnapshot;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component("sessionHttpBookingClient")
@ConditionalOnMissingBean(BookingDirectoryClient.class)
public class SessionHttpBookingClient implements BookingDirectoryClient {

    private final RestClient restClient;
    private final JwtService jwtService;

    public SessionHttpBookingClient(
            @Value("${evgrid.booking-service.url:http://localhost:8082}") String baseUrl,
            JwtService jwtService) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.jwtService = jwtService;
    }

    @Override
    @CircuitBreaker(name = "bookingService", fallbackMethod = "getBookingFallback")
    @Retry(name = "bookingService")
    public BookingSnapshot getBooking(UUID bookingId) {
        return restClient.get()
                .uri("/api/bookings/{id}", bookingId)
                .header("Authorization", "Bearer " + jwtService.generateToken("session-service", "OPERATOR"))
                .retrieve()
                .body(BookingSnapshot.class);
    }

    @Override
    @CircuitBreaker(name = "bookingService", fallbackMethod = "transitionBookingFallback")
    @Retry(name = "bookingService")
    public BookingSnapshot transitionBookingStatus(UUID bookingId, BookingStatus targetStatus) {
        return restClient.patch()
                .uri("/api/bookings/{id}/status", bookingId)
                .header("Authorization", "Bearer " + jwtService.generateToken("session-service", "OPERATOR"))
                .body(Map.of("status", targetStatus.name()))
                .retrieve()
                .body(BookingSnapshot.class);
    }

    @SuppressWarnings("unused")
    private BookingSnapshot getBookingFallback(UUID bookingId, Throwable ex) {
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "BOOKING_SERVICE_UNAVAILABLE",
                "Booking service unavailable: " + ex.getMessage());
    }

    @SuppressWarnings("unused")
    private BookingSnapshot transitionBookingFallback(UUID bookingId, BookingStatus targetStatus, Throwable ex) {
        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "BOOKING_SERVICE_UNAVAILABLE",
                "Booking service unavailable: " + ex.getMessage());
    }
}
