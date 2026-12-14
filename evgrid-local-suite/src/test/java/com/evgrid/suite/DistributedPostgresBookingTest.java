package com.evgrid.suite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class DistributedPostgresBookingTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("evgrid_booking")
            .withUsername("evgrid")
            .withPassword("evgrid_secret");

    @Test
    void flywayAndPostgresExclusionConstraintBlockOverlappingBookings() throws Exception {
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("filesystem:../booking-service/src/main/resources/db/migration")
                .load()
                .migrate();

        UUID connectorId = UUID.randomUUID();
        UUID stationId = UUID.randomUUID();

        try (Connection conn = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             Statement stmt = conn.createStatement()) {
            int inserted = stmt.executeUpdate(String.format("""
                    INSERT INTO bookings (id, station_id, station_name, connector_id, connector_code, user_id, status, slot_start, slot_end, created_at, updated_at, version)
                    VALUES ('%s', '%s', 'PG Hub', '%s', 'CCS2-1', 'driver-1', 'CONFIRMED', '2026-12-20T10:00:00Z', '2026-12-20T11:00:00Z', now(), now(), 0)
                    """, UUID.randomUUID(), stationId, connectorId));
            assertThat(inserted).isEqualTo(1);

            assertThatThrownBy(() -> stmt.executeUpdate(String.format("""
                    INSERT INTO bookings (id, station_id, station_name, connector_id, connector_code, user_id, status, slot_start, slot_end, created_at, updated_at, version)
                    VALUES ('%s', '%s', 'PG Hub', '%s', 'CCS2-1', 'driver-2', 'HOLD', '2026-12-20T10:30:00Z', '2026-12-20T11:30:00Z', now(), now(), 0)
                    """, UUID.randomUUID(), stationId, connectorId)))
                    .hasMessageContaining("no_overlapping_active_bookings");
        }
    }
}
