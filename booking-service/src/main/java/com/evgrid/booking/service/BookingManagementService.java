package com.evgrid.booking.service;

import com.evgrid.booking.domain.Booking;
import com.evgrid.booking.domain.ConnectorLock;
import com.evgrid.booking.dto.BookingDtos.BookingView;
import com.evgrid.booking.dto.BookingDtos.CreateBookingRequest;
import com.evgrid.booking.repository.BookingRepository;
import com.evgrid.booking.repository.ConnectorLockInitializer;
import com.evgrid.booking.repository.ConnectorLockRepository;
import com.evgrid.common.events.BookingEvent;
import com.evgrid.common.events.KafkaTopics;
import com.evgrid.common.exception.ApiException;
import com.evgrid.common.exception.ConflictException;
import com.evgrid.common.exception.ResourceNotFoundException;
import com.evgrid.common.infra.EventPublisher;
import com.evgrid.common.infra.HoldStore;
import com.evgrid.common.model.BookingStatus;
import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.common.model.StationStatus;
import com.evgrid.common.spi.BookingSnapshot;
import com.evgrid.common.spi.ConnectorDirectoryClient;
import com.evgrid.common.spi.ConnectorSnapshot;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingManagementService {

    private static final List<BookingStatus> BLOCKING_STATUSES = List.of(
            BookingStatus.HOLD,
            BookingStatus.CONFIRMED,
            BookingStatus.ACTIVE
    );

    private final BookingRepository bookingRepository;
    private final ConnectorLockRepository lockRepository;
    private final ConnectorLockInitializer lockInitializer;
    private final ConnectorDirectoryClient connectorClient;
    private final HoldStore holdStore;
    private final EventPublisher eventPublisher;
    private final int defaultHoldSeconds;

    public BookingManagementService(
            BookingRepository bookingRepository,
            ConnectorLockRepository lockRepository,
            ConnectorLockInitializer lockInitializer,
            ConnectorDirectoryClient connectorClient,
            HoldStore holdStore,
            EventPublisher eventPublisher,
            @Value("${evgrid.booking.default-hold-seconds:300}") int defaultHoldSeconds) {
        this.bookingRepository = bookingRepository;
        this.lockRepository = lockRepository;
        this.lockInitializer = lockInitializer;
        this.connectorClient = connectorClient;
        this.holdStore = holdStore;
        this.eventPublisher = eventPublisher;
        this.defaultHoldSeconds = defaultHoldSeconds;
    }

    @Transactional
    public BookingView createBooking(CreateBookingRequest req) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        Instant slotStart = req.slotStart().truncatedTo(ChronoUnit.MILLIS);
        Instant slotEnd = req.slotEnd().truncatedTo(ChronoUnit.MILLIS);
        if (!slotEnd.isAfter(slotStart)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SLOT", "slotEnd must be after slotStart");
        }
        if (slotEnd.isBefore(now)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PAST_SLOT", "Cannot reserve a slot in the past");
        }

        int holdSeconds = req.holdDurationSeconds() != null ? req.holdDurationSeconds() : defaultHoldSeconds;
        Duration holdTtl = Duration.ofSeconds(holdSeconds);

        // Layer 1: Distributed temporary reservation hold (Redis SET NX PX / in-memory atomic TTL)
        long slotBucket = slotStart.getEpochSecond() / 900;
        String holdKey = "evgrid:hold:connector:" + req.connectorId() + ":" + slotBucket;
        String holdToken = req.userId() + ":" + UUID.randomUUID();

        boolean holdAcquired = holdStore.acquireHold(holdKey, holdToken, holdTtl);
        if (!holdAcquired) {
            throw new ConflictException(
                    "DOUBLE_BOOKING_PREVENTED",
                    "Temporary reservation hold already active for this connector slot."
            );
        }

        try {
            // Layer 2: Database pessimistic row lock (SELECT ... FOR UPDATE) + @Version optimistic lock
            lockInitializer.ensureLockRowExists(req.connectorId());
            ConnectorLock lock = lockRepository.findByConnectorIdForUpdate(req.connectorId())
                    .orElseThrow(() -> new IllegalStateException("Connector lock row missing"));
            lock.setLastLockedAt(now);
            lockRepository.save(lock);

            // Re-expire any stale holds on this connector before checking overlap
            expireOverdueForConnector(req.connectorId(), now);

            List<Booking> overlapping = bookingRepository.findOverlappingBookings(
                    req.connectorId(), slotStart, slotEnd, BLOCKING_STATUSES);
            if (!overlapping.isEmpty()) {
                throw new ConflictException(
                        "DOUBLE_BOOKING_PREVENTED",
                        "Connector already has an overlapping booking or active hold in this time window."
                );
            }

            ConnectorSnapshot connector = connectorClient.getConnector(req.connectorId());
            if (connector.stationStatus() != StationStatus.OPERATIONAL) {
                throw new ConflictException(
                        "STATION_UNAVAILABLE",
                        "Charging station is currently " + connector.stationStatus()
                );
            }
            if (connector.status() == ConnectorStatus.FAULTED || connector.status() == ConnectorStatus.OFFLINE) {
                throw new ConflictException(
                        "CONNECTOR_UNAVAILABLE",
                        "Connector is currently " + connector.status()
                );
            }
            boolean isImmediateSlot = !slotStart.isAfter(now.plusSeconds(900));
            if (isImmediateSlot && connector.status() == ConnectorStatus.CHARGING) {
                throw new ConflictException(
                        "CONNECTOR_OCCUPIED",
                        "Connector is currently in an active charging session."
                );
            }

            BookingStatus initialStatus = req.holdOnly() ? BookingStatus.HOLD : BookingStatus.CONFIRMED;
            Booking booking = new Booking();
            booking.setStationId(connector.stationId());
            booking.setStationName(connector.stationName());
            booking.setConnectorId(connector.connectorId());
            booking.setConnectorCode(connector.connectorCode());
            booking.setUserId(req.userId());
            booking.setVehiclePlate(req.vehiclePlate());
            booking.setStatus(initialStatus);
            booking.setSlotStart(slotStart);
            booking.setSlotEnd(slotEnd);
            booking.setHoldExpiresAt(req.holdOnly() ? now.plus(holdTtl) : null);
            booking.setHoldKey(holdKey);
            booking.setHoldToken(holdToken);
            booking.setCreatedAt(now);
            booking.setUpdatedAt(now);

            Booking saved = bookingRepository.save(booking);

            if (!req.holdOnly()) {
                holdStore.releaseHold(holdKey, holdToken);
            }

            if (isImmediateSlot && connector.status() == ConnectorStatus.AVAILABLE) {
                connectorClient.updateConnectorStatus(
                        connector.connectorId(),
                        ConnectorStatus.RESERVED,
                        req.holdOnly() ? "BOOKING_HOLD" : "BOOKING_CONFIRMED"
                );
            }

            publishBookingEvent(saved, req.holdOnly() ? "Temporary reservation hold acquired" : "Booking confirmed");
            return toView(saved);
        } catch (DataIntegrityViolationException ex) {
            holdStore.releaseHold(holdKey, holdToken);
            throw new ConflictException(
                    "DOUBLE_BOOKING_PREVENTED",
                    "Database exclusion constraint prevented an overlapping booking."
            );
        } catch (RuntimeException ex) {
            holdStore.releaseHold(holdKey, holdToken);
            throw ex;
        }
    }

    @Transactional
    public BookingView confirmHold(UUID bookingId) {
        Booking booking = findBookingOrThrow(bookingId);
        Instant now = Instant.now();

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return toView(booking);
        }
        if (booking.getStatus() != BookingStatus.HOLD) {
            throw new ConflictException("INVALID_STATE", "Only HOLD bookings can be confirmed. Current: " + booking.getStatus());
        }
        if (booking.getHoldExpiresAt() != null && !booking.getHoldExpiresAt().isAfter(now)) {
            expireSingleHold(booking, now);
            throw new ConflictException("HOLD_EXPIRED", "Reservation hold has expired.");
        }

        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setHoldExpiresAt(null);
        booking.setUpdatedAt(now);
        Booking saved = bookingRepository.save(booking);

        if (booking.getHoldKey() != null && booking.getHoldToken() != null) {
            holdStore.releaseHold(booking.getHoldKey(), booking.getHoldToken());
        }

        publishBookingEvent(saved, "Reservation hold confirmed");
        return toView(saved);
    }

    @Transactional
    public BookingView cancelBooking(UUID bookingId) {
        Booking booking = findBookingOrThrow(bookingId);
        if (booking.getStatus() == BookingStatus.CANCELLED || booking.getStatus() == BookingStatus.EXPIRED) {
            return toView(booking);
        }
        if (booking.getStatus() == BookingStatus.ACTIVE || booking.getStatus() == BookingStatus.COMPLETED) {
            throw new ConflictException("CANNOT_CANCEL", "Cannot cancel booking in status " + booking.getStatus());
        }

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setUpdatedAt(Instant.now());
        Booking saved = bookingRepository.save(booking);

        releaseHoldAndRestoreConnector(saved, "BOOKING_CANCELLED");
        publishBookingEvent(saved, "Booking cancelled");
        return toView(saved);
    }

    @Transactional
    public BookingSnapshot transitionBookingStatus(UUID bookingId, BookingStatus targetStatus) {
        Booking booking = findBookingOrThrow(bookingId);
        booking.setStatus(targetStatus);
        booking.setUpdatedAt(Instant.now());
        Booking saved = bookingRepository.save(booking);
        if (targetStatus == BookingStatus.COMPLETED || targetStatus == BookingStatus.CANCELLED || targetStatus == BookingStatus.EXPIRED) {
            if (booking.getHoldKey() != null && booking.getHoldToken() != null) {
                holdStore.releaseHold(booking.getHoldKey(), booking.getHoldToken());
            }
        }
        publishBookingEvent(saved, "Booking status changed to " + targetStatus);
        return toSnapshot(saved);
    }

    @Transactional
    public int expireOverdueHolds() {
        Instant now = Instant.now();
        List<Booking> expired = bookingRepository.findExpiredHolds(BookingStatus.HOLD, now);
        for (Booking booking : expired) {
            expireSingleHold(booking, now);
        }
        return expired.size();
    }

    @Transactional(readOnly = true)
    public List<BookingView> listBookings(String userId, UUID stationId) {
        List<Booking> items;
        if (userId != null && !userId.isBlank()) {
            items = bookingRepository.findByUserIdOrderByCreatedAtDesc(userId);
        } else if (stationId != null) {
            items = bookingRepository.findByStationIdOrderBySlotStartDesc(stationId);
        } else {
            items = bookingRepository.findAllByOrderByCreatedAtDesc();
        }
        return items.stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public BookingView getBooking(UUID bookingId) {
        return toView(findBookingOrThrow(bookingId));
    }

    @Transactional(readOnly = true)
    public BookingSnapshot getBookingSnapshot(UUID bookingId) {
        return toSnapshot(findBookingOrThrow(bookingId));
    }

    private void expireOverdueForConnector(UUID connectorId, Instant now) {
        List<Booking> expired = bookingRepository.findExpiredHolds(BookingStatus.HOLD, now).stream()
                .filter(b -> b.getConnectorId().equals(connectorId))
                .toList();
        for (Booking b : expired) {
            expireSingleHold(b, now);
        }
    }

    private void expireSingleHold(Booking booking, Instant now) {
        booking.setStatus(BookingStatus.EXPIRED);
        booking.setUpdatedAt(now);
        Booking saved = bookingRepository.save(booking);
        releaseHoldAndRestoreConnector(saved, "BOOKING_HOLD_EXPIRED");
        publishBookingEvent(saved, "Reservation hold expired");
    }

    private void releaseHoldAndRestoreConnector(Booking booking, String reason) {
        if (booking.getHoldKey() != null && booking.getHoldToken() != null) {
            holdStore.releaseHold(booking.getHoldKey(), booking.getHoldToken());
        }
        long remainingActive = bookingRepository.countByConnectorIdAndStatusIn(
                booking.getConnectorId(),
                List.of(BookingStatus.HOLD, BookingStatus.CONFIRMED, BookingStatus.ACTIVE)
        );
        if (remainingActive == 0) {
            try {
                ConnectorSnapshot current = connectorClient.getConnector(booking.getConnectorId());
                if (current.status() == ConnectorStatus.RESERVED) {
                    connectorClient.updateConnectorStatus(booking.getConnectorId(), ConnectorStatus.AVAILABLE, reason);
                }
            } catch (Exception ignored) {
                // Best effort sync; station-service also listens to Kafka events
            }
        }
    }

    private void publishBookingEvent(Booking b, String message) {
        eventPublisher.publish(
                KafkaTopics.BOOKING_EVENTS,
                b.getId().toString(),
                new BookingEvent(
                        b.getId(),
                        b.getStationId(),
                        b.getConnectorId(),
                        b.getUserId(),
                        b.getStatus(),
                        b.getSlotStart(),
                        b.getSlotEnd(),
                        b.getHoldExpiresAt(),
                        message,
                        Instant.now()
                )
        );
    }

    private Booking findBookingOrThrow(UUID bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));
    }

    private BookingView toView(Booking b) {
        long remaining = 0L;
        if (b.getStatus() == BookingStatus.HOLD && b.getHoldExpiresAt() != null) {
            remaining = Math.max(0L, Duration.between(Instant.now(), b.getHoldExpiresAt()).toSeconds());
        }
        return new BookingView(
                b.getId(),
                b.getStationId(),
                b.getStationName(),
                b.getConnectorId(),
                b.getConnectorCode(),
                b.getUserId(),
                b.getVehiclePlate(),
                b.getStatus(),
                b.getSlotStart(),
                b.getSlotEnd(),
                b.getHoldExpiresAt(),
                remaining,
                b.getCreatedAt(),
                b.getUpdatedAt(),
                b.getVersion()
        );
    }

    private BookingSnapshot toSnapshot(Booking b) {
        return new BookingSnapshot(
                b.getId(),
                b.getStationId(),
                b.getConnectorId(),
                b.getUserId(),
                b.getStatus(),
                b.getSlotStart(),
                b.getSlotEnd()
        );
    }
}
