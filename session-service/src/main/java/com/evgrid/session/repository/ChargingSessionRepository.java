package com.evgrid.session.repository;

import com.evgrid.common.model.SessionStatus;
import com.evgrid.session.domain.ChargingSession;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChargingSessionRepository extends JpaRepository<ChargingSession, UUID> {
    List<ChargingSession> findByStatus(SessionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ChargingSession s WHERE s.status = :status")
    List<ChargingSession> findByStatusForUpdate(@Param("status") SessionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ChargingSession s WHERE s.id = :id")
    Optional<ChargingSession> findByIdForUpdate(@Param("id") UUID id);

    List<ChargingSession> findByUserIdOrderByStartedAtDesc(String userId);
    List<ChargingSession> findAllByOrderByStartedAtDesc();
}
