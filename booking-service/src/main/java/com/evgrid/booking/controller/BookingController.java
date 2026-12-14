package com.evgrid.booking.controller;

import com.evgrid.booking.dto.BookingDtos.*;
import com.evgrid.booking.service.BookingManagementService;
import com.evgrid.common.spi.BookingSnapshot;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
@CrossOrigin(origins = "*")
public class BookingController {

    private final BookingManagementService bookingService;

    public BookingController(BookingManagementService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingView createBooking(@Valid @RequestBody CreateBookingRequest request) {
        return bookingService.createBooking(request);
    }

    @GetMapping
    public List<BookingView> listBookings(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) UUID stationId) {
        return bookingService.listBookings(userId, stationId);
    }

    @GetMapping("/{bookingId}")
    public BookingView getBooking(@PathVariable UUID bookingId) {
        return bookingService.getBooking(bookingId);
    }

    @PostMapping("/{bookingId}/confirm")
    public BookingView confirmHold(@PathVariable UUID bookingId) {
        return bookingService.confirmHold(bookingId);
    }

    @PostMapping("/{bookingId}/cancel")
    public BookingView cancelBooking(@PathVariable UUID bookingId) {
        return bookingService.cancelBooking(bookingId);
    }

    @PatchMapping("/{bookingId}/status")
    public BookingSnapshot transitionStatus(
            @PathVariable UUID bookingId,
            @Valid @RequestBody TransitionBookingRequest request) {
        return bookingService.transitionBookingStatus(bookingId, request.status());
    }

    @PostMapping("/expire-overdue")
    public ExpirySweepResult expireOverdue() {
        return new ExpirySweepResult(bookingService.expireOverdueHolds());
    }
}
