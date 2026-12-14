package com.evgrid.common.spi;

import com.evgrid.common.model.BookingStatus;
import java.util.UUID;

public interface BookingDirectoryClient {
    BookingSnapshot getBooking(UUID bookingId);

    BookingSnapshot transitionBookingStatus(UUID bookingId, BookingStatus targetStatus);
}
