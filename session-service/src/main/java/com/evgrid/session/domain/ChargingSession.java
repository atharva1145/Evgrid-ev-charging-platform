package com.evgrid.session.domain;

import com.evgrid.common.model.ConnectorType;
import com.evgrid.common.model.SessionStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "charging_sessions")
public class ChargingSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID bookingId;

    @Column(nullable = false)
    private UUID stationId;

    @Column(nullable = false)
    private String stationName;

    @Column(nullable = false)
    private UUID connectorId;

    @Column(nullable = false)
    private String connectorCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ConnectorType connectorType;

    @Column(nullable = false)
    private String userId;

    private String vehicleModel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SessionStatus status = SessionStatus.INITIATED;

    @Column(nullable = false)
    private double maxPowerKw;

    @Column(nullable = false)
    private double currentPowerKw;

    @Column(nullable = false)
    private double voltageV = 400.0;

    @Column(nullable = false)
    private double currentA = 0.0;

    @Column(nullable = false)
    private double energyDeliveredKwh = 0.0;

    @Column(nullable = false)
    private double batteryCapacityKwh = 75.0;

    @Column(nullable = false)
    private double initialSocPercent = 22.0;

    @Column(nullable = false)
    private double socPercent = 22.0;

    @Column(nullable = false)
    private double targetSocPercent = 85.0;

    @Column(nullable = false)
    private double batteryTempC = 29.0;

    @Column(nullable = false, precision = 10, scale = 4)
    private BigDecimal pricePerKwh;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal runningCost = BigDecimal.ZERO;

    @Column(nullable = false)
    private long idleMinutes = 0L;

    @Column(nullable = false, precision = 10, scale = 4)
    private BigDecimal idleFeePerMinute = new BigDecimal("0.2500");

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal idleFeeAmount = BigDecimal.ZERO;

    @Column(nullable = false)
    private String currency = "USD";

    @Column(nullable = false, updatable = false)
    private Instant startedAt = Instant.now();

    private Instant completedChargingAt;

    private Instant endedAt;

    @Column(nullable = false)
    private Instant lastTelemetryAt = Instant.now();

    @Version
    private Long version;

    public ChargingSession() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public UUID getBookingId() { return bookingId; }
    public void setBookingId(UUID bookingId) { this.bookingId = bookingId; }

    public UUID getStationId() { return stationId; }
    public void setStationId(UUID stationId) { this.stationId = stationId; }

    public String getStationName() { return stationName; }
    public void setStationName(String stationName) { this.stationName = stationName; }

    public UUID getConnectorId() { return connectorId; }
    public void setConnectorId(UUID connectorId) { this.connectorId = connectorId; }

    public String getConnectorCode() { return connectorCode; }
    public void setConnectorCode(String connectorCode) { this.connectorCode = connectorCode; }

    public ConnectorType getConnectorType() { return connectorType; }
    public void setConnectorType(ConnectorType connectorType) { this.connectorType = connectorType; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getVehicleModel() { return vehicleModel; }
    public void setVehicleModel(String vehicleModel) { this.vehicleModel = vehicleModel; }

    public SessionStatus getStatus() { return status; }
    public void setStatus(SessionStatus status) { this.status = status; }

    public double getMaxPowerKw() { return maxPowerKw; }
    public void setMaxPowerKw(double maxPowerKw) { this.maxPowerKw = maxPowerKw; }

    public double getCurrentPowerKw() { return currentPowerKw; }
    public void setCurrentPowerKw(double currentPowerKw) { this.currentPowerKw = currentPowerKw; }

    public double getVoltageV() { return voltageV; }
    public void setVoltageV(double voltageV) { this.voltageV = voltageV; }

    public double getCurrentA() { return currentA; }
    public void setCurrentA(double currentA) { this.currentA = currentA; }

    public double getEnergyDeliveredKwh() { return energyDeliveredKwh; }
    public void setEnergyDeliveredKwh(double energyDeliveredKwh) { this.energyDeliveredKwh = energyDeliveredKwh; }

    public double getBatteryCapacityKwh() { return batteryCapacityKwh; }
    public void setBatteryCapacityKwh(double batteryCapacityKwh) { this.batteryCapacityKwh = batteryCapacityKwh; }

    public double getInitialSocPercent() { return initialSocPercent; }
    public void setInitialSocPercent(double initialSocPercent) { this.initialSocPercent = initialSocPercent; }

    public double getSocPercent() { return socPercent; }
    public void setSocPercent(double socPercent) { this.socPercent = socPercent; }

    public double getTargetSocPercent() { return targetSocPercent; }
    public void setTargetSocPercent(double targetSocPercent) { this.targetSocPercent = targetSocPercent; }

    public double getBatteryTempC() { return batteryTempC; }
    public void setBatteryTempC(double batteryTempC) { this.batteryTempC = batteryTempC; }

    public BigDecimal getPricePerKwh() { return pricePerKwh; }
    public void setPricePerKwh(BigDecimal pricePerKwh) { this.pricePerKwh = pricePerKwh; }

    public BigDecimal getRunningCost() { return runningCost; }
    public void setRunningCost(BigDecimal runningCost) { this.runningCost = runningCost; }

    public long getIdleMinutes() { return idleMinutes; }
    public void setIdleMinutes(long idleMinutes) { this.idleMinutes = idleMinutes; }

    public BigDecimal getIdleFeePerMinute() { return idleFeePerMinute; }
    public void setIdleFeePerMinute(BigDecimal idleFeePerMinute) { this.idleFeePerMinute = idleFeePerMinute; }

    public BigDecimal getIdleFeeAmount() { return idleFeeAmount; }
    public void setIdleFeeAmount(BigDecimal idleFeeAmount) { this.idleFeeAmount = idleFeeAmount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }

    public Instant getCompletedChargingAt() { return completedChargingAt; }
    public void setCompletedChargingAt(Instant completedChargingAt) { this.completedChargingAt = completedChargingAt; }

    public Instant getEndedAt() { return endedAt; }
    public void setEndedAt(Instant endedAt) { this.endedAt = endedAt; }

    public Instant getLastTelemetryAt() { return lastTelemetryAt; }
    public void setLastTelemetryAt(Instant lastTelemetryAt) { this.lastTelemetryAt = lastTelemetryAt; }

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
