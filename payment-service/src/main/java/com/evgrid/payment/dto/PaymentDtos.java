package com.evgrid.payment.dto;

import com.evgrid.common.model.PaymentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class PaymentDtos {
    private PaymentDtos() {}

    public record CreatePaymentIntentRequest(
            @NotNull UUID sessionId,
            UUID bookingId,
            UUID stationId,
            @NotBlank String userId,
            @DecimalMin("0.0") double energyKwh,
            @NotNull @DecimalMin("0.01") BigDecimal pricePerKwh,
            Long idleMinutes,
            BigDecimal idleFee,
            String currency,
            String idempotencyKey
    ) {}

    public record CapturePaymentRequest(
            @NotBlank String paymentMethodToken
    ) {}

    public record PaymentView(
            UUID id,
            UUID sessionId,
            UUID bookingId,
            UUID stationId,
            String userId,
            String invoiceNumber,
            double energyKwh,
            BigDecimal pricePerKwh,
            BigDecimal energyCost,
            BigDecimal sessionFee,
            long idleMinutes,
            BigDecimal idleFee,
            BigDecimal taxAmount,
            BigDecimal totalAmount,
            String currency,
            PaymentStatus status,
            String gatewayProvider,
            String gatewayIntentId,
            String paymentMethodToken,
            String failureReason,
            Instant createdAt,
            Instant paidAt
    ) {}

    public record PaymentAnalyticsSummary(
            long totalInvoices,
            long capturedCount,
            long pendingCount,
            long failedCount,
            long refundedCount,
            BigDecimal totalCapturedRevenue,
            BigDecimal totalPendingAmount,
            BigDecimal totalTaxCollected,
            BigDecimal totalRefundedAmount
    ) {}
}
