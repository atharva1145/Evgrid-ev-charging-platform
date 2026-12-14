package com.evgrid.booking.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BookingExpiryScheduler {

    private final BookingManagementService bookingService;

    public BookingExpiryScheduler(BookingManagementService bookingService) {
        this.bookingService = bookingService;
    }

    @Scheduled(fixedDelay = 15000)
    public void sweepExpiredHolds() {
        bookingService.expireOverdueHolds();
    }
}
