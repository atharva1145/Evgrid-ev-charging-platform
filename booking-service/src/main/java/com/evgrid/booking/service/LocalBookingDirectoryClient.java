package com.evgrid.booking.service;

import com.evgrid.common.model.BookingStatus;
import com.evgrid.common.spi.BookingDirectoryClient;
import com.evgrid.common.spi.BookingSnapshot;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class LocalBookingDirectoryClient implements BookingDirectoryClient {

    private final BookingManagementService bookingService;

    public LocalBookingDirectoryClient(BookingManagementService bookingService) {
        this.bookingService = bookingService;
    }

    @Override
    public BookingSnapshot getBooking(UUID bookingId) {
        return bookingService.getBookingSnapshot(bookingId);
    }

    @Override
    public BookingSnapshot transitionBookingStatus(UUID bookingId, BookingStatus targetStatus) {
        return bookingService.transitionBookingStatus(bookingId, targetStatus);
    }
}
