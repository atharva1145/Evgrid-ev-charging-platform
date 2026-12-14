package com.evgrid.booking.dto;

import com.evgrid.common.model.BookingStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public final class BookingDtos {
    private BookingDtos() {}

    public record CreateBookingRequest(
            @NotNull UUID connectorId,
            @NotBlank String userId,
            String vehiclePlate,
            @NotNull Instant slotStart,
            @NotNull Instant slotEnd,
            boolean holdOnly,
            @Min(10) @Max(1800) Integer holdDurationSeconds
    ) {}

    public record TransitionBookingRequest(@NotNull BookingStatus status) {}

    public record BookingView(
            UUID id,
            UUID stationId,
            String stationName,
            UUID connectorId,
            String connectorCode,
            String userId,
            String vehiclePlate,
            BookingStatus status,
            Instant slotStart,
            Instant slotEnd,
            Instant holdExpiresAt,
            long holdRemainingSeconds,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {}

    public record ExpirySweepResult(int expiredCount) {}
}
