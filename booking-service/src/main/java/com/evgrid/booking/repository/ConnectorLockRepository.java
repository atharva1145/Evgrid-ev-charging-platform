package com.evgrid.booking.repository;

import com.evgrid.booking.domain.ConnectorLock;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConnectorLockRepository extends JpaRepository<ConnectorLock, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM ConnectorLock l WHERE l.connectorId = :connectorId")
    Optional<ConnectorLock> findByConnectorIdForUpdate(@Param("connectorId") UUID connectorId);
}
