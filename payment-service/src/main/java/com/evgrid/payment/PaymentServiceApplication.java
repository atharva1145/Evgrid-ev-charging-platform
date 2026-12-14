package com.evgrid.payment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"com.evgrid.payment", "com.evgrid.common"})
@EntityScan(basePackages = {"com.evgrid.payment", "com.evgrid.common.outbox"})
@EnableJpaRepositories(basePackages = {"com.evgrid.payment", "com.evgrid.common.outbox"})
@EnableScheduling
public class PaymentServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(PaymentServiceApplication.class, args);
    }
}
