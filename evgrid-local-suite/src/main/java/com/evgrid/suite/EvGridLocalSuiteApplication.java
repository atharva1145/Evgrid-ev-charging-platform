package com.evgrid.suite;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ComponentScan(
        basePackages = "com.evgrid",
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.REGEX,
                pattern = "com\\.evgrid\\.(station|booking|session|payment|notification)\\..*Application"
        )
)
@EntityScan(basePackages = "com.evgrid")
@EnableJpaRepositories(basePackages = "com.evgrid")
@EnableScheduling
public class EvGridLocalSuiteApplication {
    public static void main(String[] args) {
        SpringApplication.run(EvGridLocalSuiteApplication.class, args);
    }
}
