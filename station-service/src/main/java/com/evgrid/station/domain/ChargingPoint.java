package com.evgrid.station.domain;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "charging_points")
public class ChargingPoint {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "station_id", nullable = false)
    private ChargingStation station;

    @Column(nullable = false)
    private String code;

    @Column(nullable = false)
    private String model;

    @Column(nullable = false)
    private double maxTotalPowerKw;

    private String firmwareVersion = "OCPP-2.0.1";

    @Column(nullable = false)
    private boolean online = true;

    @OneToMany(mappedBy = "chargingPoint", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Connector> connectors = new ArrayList<>();

    public ChargingPoint() {}

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public ChargingStation getStation() { return station; }
    public void setStation(ChargingStation station) { this.station = station; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public double getMaxTotalPowerKw() { return maxTotalPowerKw; }
    public void setMaxTotalPowerKw(double maxTotalPowerKw) { this.maxTotalPowerKw = maxTotalPowerKw; }

    public String getFirmwareVersion() { return firmwareVersion; }
    public void setFirmwareVersion(String firmwareVersion) { this.firmwareVersion = firmwareVersion; }

    public boolean isOnline() { return online; }
    public void setOnline(boolean online) { this.online = online; }

    public List<Connector> getConnectors() { return connectors; }
    public void setConnectors(List<Connector> connectors) { this.connectors = connectors; }
}
