package com.evgrid.station.service;

import com.evgrid.common.model.ConnectorStatus;
import com.evgrid.common.model.ConnectorType;
import com.evgrid.common.model.StationStatus;
import com.evgrid.station.dto.StationDtos.*;
import com.evgrid.station.repository.ChargingStationRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class StationDataSeeder implements CommandLineRunner {

    private final ChargingStationRepository stationRepository;
    private final StationManagementService stationService;

    public StationDataSeeder(ChargingStationRepository stationRepository, StationManagementService stationService) {
        this.stationRepository = stationRepository;
        this.stationService = stationService;
    }

    @Override
    public void run(String... args) {
        if (stationRepository.count() > 0) {
            return;
        }

        StationView s1 = stationService.registerStation(new CreateStationRequest(
                "EVGrid Shivajinagar HyperHub",
                "EVGrid Core Network",
                "JM Road, Shivajinagar",
                "Pune, MH",
                "IN",
                18.5246,
                73.8478,
                "Lounge, High-Speed Wi-Fi, 24/7 Security, Cafe",
                List.of(
                        new CreateChargingPointRequest("CP-PUN-01", "Kempower Satellite 320", 320.0, "OCPP-2.0.1", List.of(
                                new CreateConnectorRequest("CCS2-A1", ConnectorType.CCS2, 160.0, 800, 250, new BigDecimal("0.44"), "USD"),
                                new CreateConnectorRequest("NACS-A2", ConnectorType.NACS, 250.0, 800, 350, new BigDecimal("0.46"), "USD")
                        )),
                        new CreateChargingPointRequest("CP-PUN-02", "ABB Terra AC Wallbox", 44.0, "OCPP-2.0.1", List.of(
                                new CreateConnectorRequest("T2-B1", ConnectorType.TYPE_2, 22.0, 400, 32, new BigDecimal("0.26"), "USD"),
                                new CreateConnectorRequest("CHAD-B2", ConnectorType.CHADEMO, 50.0, 400, 125, new BigDecimal("0.36"), "USD")
                        ))
                )
        ));

        StationView s2 = stationService.registerStation(new CreateStationRequest(
                "Hinjewadi Phase 2 Tech Corridor",
                "EVGrid Core Network",
                "Rajiv Gandhi Infotech Park, Hinjewadi",
                "Pune, MH",
                "IN",
                18.5913,
                73.7389,
                "IT Park Parking, Restrooms, Rest Area",
                List.of(
                        new CreateChargingPointRequest("CP-HIN-01", "Alpitronic Hypercharger HYC300", 300.0, "OCPP-2.0.1", List.of(
                                new CreateConnectorRequest("CCS2-H1", ConnectorType.CCS2, 150.0, 800, 220, new BigDecimal("0.42"), "USD"),
                                new CreateConnectorRequest("CCS2-H2", ConnectorType.CCS2, 150.0, 800, 220, new BigDecimal("0.42"), "USD")
                        )),
                        new CreateChargingPointRequest("CP-HIN-02", "Tritium RTM75", 75.0, "OCPP-1.6J", List.of(
                                new CreateConnectorRequest("NACS-H3", ConnectorType.NACS, 75.0, 400, 180, new BigDecimal("0.38"), "USD")
                        ))
                )
        ));

        // Pre-mark one connector as CHARGING on s2 to show realistic mixed live occupancy
        var s2FirstConnector = s2.chargingPoints().get(0).connectors().get(0).id();
        stationService.updateConnectorStatus(s2FirstConnector, ConnectorStatus.CHARGING, "SEED_ACTIVE_SESSION");

        stationService.registerStation(new CreateStationRequest(
                "Koregaon Park Solar Plaza",
                "MahaGreen Mobility",
                "North Main Road, Koregaon Park",
                "Pune, MH",
                "IN",
                18.5362,
                73.8940,
                "Cafe Adjacent, Restrooms, Solar Canopy",
                List.of(
                        new CreateChargingPointRequest("CP-KP-01", "Delta Ultra Fast 200", 200.0, "OCPP-2.0.1", List.of(
                                new CreateConnectorRequest("CCS2-K1", ConnectorType.CCS2, 180.0, 800, 250, new BigDecimal("0.40"), "USD"),
                                new CreateConnectorRequest("TYPE2-K2", ConnectorType.TYPE_2, 22.0, 400, 32, new BigDecimal("0.24"), "USD")
                        ))
                )
        ));

        StationView s4 = stationService.registerStation(new CreateStationRequest(
                "Kothrud Metro Mobility Hub",
                "MahaGreen Mobility",
                "Paud Road, Kothrud",
                "Pune, MH",
                "IN",
                18.5074,
                73.8077,
                "Metro Adjacent, 24/7 Valet, Wi-Fi",
                List.of(
                        new CreateChargingPointRequest("CP-KOT-01", "ABB Terra 184", 184.0, "OCPP-2.0.1", List.of(
                                new CreateConnectorRequest("CCS2-M1", ConnectorType.CCS2, 150.0, 800, 200, new BigDecimal("0.41"), "USD"),
                                new CreateConnectorRequest("CHAD-M2", ConnectorType.CHADEMO, 50.0, 400, 125, new BigDecimal("0.35"), "USD")
                        ))
                )
        ));
        stationService.updateStationStatus(s4.id(), StationStatus.MAINTENANCE);

        stationService.registerStation(new CreateStationRequest(
                "Viman Nagar Airport Express",
                "DeccanGrid Energy",
                "Symbiosis Road, Viman Nagar",
                "Pune, MH",
                "IN",
                18.5679,
                73.9143,
                "Airport Corridor, Fleet Priority, Lounge",
                List.of(
                        new CreateChargingPointRequest("CP-VIM-01", "Kempower Movable 350", 350.0, "OCPP-2.0.1", List.of(
                                new CreateConnectorRequest("CCS2-V1", ConnectorType.CCS2, 250.0, 800, 350, new BigDecimal("0.39"), "USD"),
                                new CreateConnectorRequest("GBT-V2", ConnectorType.GBT_DC, 120.0, 750, 200, new BigDecimal("0.37"), "USD")
                        ))
                )
        ));

        if (s1.id() == null) {
            throw new IllegalStateException("Failed to seed initial station");
        }
    }
}
