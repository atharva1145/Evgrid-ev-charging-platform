package com.evgrid.station;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"com.evgrid.station", "com.evgrid.common"})
@EntityScan(basePackages = {"com.evgrid.station", "com.evgrid.common.outbox"})
@EnableJpaRepositories(basePackages = {"com.evgrid.station", "com.evgrid.common.outbox"})
@EnableScheduling
public class StationServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(StationServiceApplication.class, args);
    }
}
