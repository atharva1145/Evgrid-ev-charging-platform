package com.evgrid.station.repository;

import com.evgrid.station.domain.ChargingPoint;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChargingPointRepository extends JpaRepository<ChargingPoint, UUID> {}
