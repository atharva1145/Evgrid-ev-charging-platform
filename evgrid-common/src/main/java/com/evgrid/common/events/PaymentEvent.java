package com.evgrid.common.events;

import com.evgrid.common.model.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentEvent(
        UUID paymentId,
        UUID sessionId,
        UUID bookingId,
        String userId,
        PaymentStatus status,
        BigDecimal amount,
        String currency,
        String gatewayReference,
        String message,
        Instant occurredAt
) {}
