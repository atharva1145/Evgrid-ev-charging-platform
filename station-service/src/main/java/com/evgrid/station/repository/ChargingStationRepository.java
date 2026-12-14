package com.evgrid.station.repository;

import com.evgrid.station.domain.ChargingStation;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChargingStationRepository extends JpaRepository<ChargingStation, UUID> {
    Optional<ChargingStation> findByExternalOcmId(Long externalOcmId);
}
