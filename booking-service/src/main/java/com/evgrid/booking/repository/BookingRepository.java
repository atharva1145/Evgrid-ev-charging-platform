package com.evgrid.booking.repository;

import com.evgrid.booking.domain.Booking;
import com.evgrid.common.model.BookingStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    @Query("""
            SELECT b FROM Booking b
            WHERE b.connectorId = :connectorId
              AND b.status IN :activeStatuses
              AND b.slotStart < :slotEnd
              AND b.slotEnd > :slotStart
            """)
    List<Booking> findOverlappingBookings(
            @Param("connectorId") UUID connectorId,
            @Param("slotStart") Instant slotStart,
            @Param("slotEnd") Instant slotEnd,
            @Param("activeStatuses") Collection<BookingStatus> activeStatuses
    );

    @Query("""
            SELECT b FROM Booking b
            WHERE b.status = :holdStatus AND b.holdExpiresAt IS NOT NULL AND b.holdExpiresAt <= :now
            """)
    List<Booking> findExpiredHolds(@Param("holdStatus") BookingStatus holdStatus, @Param("now") Instant now);

    List<Booking> findByUserIdOrderByCreatedAtDesc(String userId);

    List<Booking> findByStationIdOrderBySlotStartDesc(UUID stationId);

    List<Booking> findAllByOrderByCreatedAtDesc();

    long countByConnectorIdAndStatusIn(UUID connectorId, Collection<BookingStatus> statuses);
}
