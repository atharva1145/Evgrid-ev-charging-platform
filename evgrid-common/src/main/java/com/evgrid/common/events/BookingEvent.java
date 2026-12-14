package com.evgrid.common.events;

import com.evgrid.common.model.BookingStatus;
import java.time.Instant;
import java.util.UUID;

public record BookingEvent(
        UUID bookingId,
        UUID stationId,
        UUID connectorId,
        String userId,
        BookingStatus status,
        Instant slotStart,
        Instant slotEnd,
        Instant holdExpiresAt,
        String message,
        Instant occurredAt
) {}
