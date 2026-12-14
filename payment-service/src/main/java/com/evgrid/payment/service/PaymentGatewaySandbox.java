package com.evgrid.payment.service;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class PaymentGatewaySandbox {

    public record SandboxChargeResult(
            boolean success,
            String gatewayIntentId,
            String failureReason
    ) {}

    public String createSandboxIntentId() {
        return "pi_sandbox_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    public SandboxChargeResult capture(String intentId, BigDecimal amount, String currency, String paymentMethodToken) {
        if (paymentMethodToken == null || paymentMethodToken.isBlank()) {
            return new SandboxChargeResult(false, intentId, "Missing sandbox payment method token");
        }
        String normalized = paymentMethodToken.trim().toLowerCase();
        if (normalized.contains("decline") || normalized.contains("fail")) {
            return new SandboxChargeResult(false, intentId, "Card declined by sandbox issuer (insufficient funds)");
        }
        return new SandboxChargeResult(true, intentId, null);
    }
}
