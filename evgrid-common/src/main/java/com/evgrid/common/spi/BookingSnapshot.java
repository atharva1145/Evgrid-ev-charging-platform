package com.evgrid.common.spi;

import com.evgrid.common.model.BookingStatus;
import java.time.Instant;
import java.util.UUID;

public record BookingSnapshot(
        UUID bookingId,
        UUID stationId,
        UUID connectorId,
        String userId,
        BookingStatus status,
        Instant slotStart,
        Instant slotEnd
) {}
