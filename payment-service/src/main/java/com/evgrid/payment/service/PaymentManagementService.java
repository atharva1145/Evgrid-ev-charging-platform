package com.evgrid.payment.service;

import com.evgrid.common.events.KafkaTopics;
import com.evgrid.common.events.PaymentEvent;
import com.evgrid.common.events.SessionLifecycleEvent;
import com.evgrid.common.exception.ConflictException;
import com.evgrid.common.exception.ResourceNotFoundException;
import com.evgrid.common.infra.EventPublisher;
import com.evgrid.common.model.PaymentStatus;
import com.evgrid.common.model.SessionStatus;
import com.evgrid.payment.domain.PaymentRecord;
import com.evgrid.payment.dto.PaymentDtos.*;
import com.evgrid.payment.repository.PaymentRecordRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentManagementService {

    private final PaymentRecordRepository paymentRepository;
    private final PaymentGatewaySandbox sandboxGateway;
    private final EventPublisher eventPublisher;
    private final BigDecimal defaultSessionFee;
    private final BigDecimal taxRate;

    public PaymentManagementService(
            PaymentRecordRepository paymentRepository,
            PaymentGatewaySandbox sandboxGateway,
            EventPublisher eventPublisher,
            @Value("${evgrid.billing.session-fee:0.75}") BigDecimal defaultSessionFee,
            @Value("${evgrid.billing.tax-rate:0.08}") BigDecimal taxRate) {
        this.paymentRepository = paymentRepository;
        this.sandboxGateway = sandboxGateway;
        this.eventPublisher = eventPublisher;
        this.defaultSessionFee = defaultSessionFee;
        this.taxRate = taxRate;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public PaymentView createInvoiceForSession(SessionLifecycleEvent event) {
        if (event.status() != SessionStatus.COMPLETED) {
            return null;
        }
        Optional<PaymentRecord> existing = paymentRepository.findBySessionId(event.sessionId());
        if (existing.isPresent()) {
            return toView(existing.get());
        }
        return createIntent(new CreatePaymentIntentRequest(
                event.sessionId(),
                event.bookingId(),
                event.stationId(),
                event.userId(),
                event.totalEnergyKwh(),
                event.pricePerKwh(),
                event.idleMinutes(),
                event.idleFeeAmount(),
                event.currency(),
                "session-" + event.sessionId()
        ));
    }

    @Transactional
    public PaymentView createIntent(CreatePaymentIntentRequest req) {
        if (req.idempotencyKey() != null && !req.idempotencyKey().isBlank()) {
            Optional<PaymentRecord> byKey = paymentRepository.findByIdempotencyKey(req.idempotencyKey());
            if (byKey.isPresent()) {
                return toView(byKey.get());
            }
        }
        Optional<PaymentRecord> bySession = paymentRepository.findBySessionId(req.sessionId());
        if (bySession.isPresent()) {
            return toView(bySession.get());
        }

        BigDecimal energyCost = req.pricePerKwh()
                .multiply(BigDecimal.valueOf(req.energyKwh()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal sessionFee = defaultSessionFee.setScale(2, RoundingMode.HALF_UP);
        long idleMinutes = req.idleMinutes() != null ? Math.max(0L, req.idleMinutes()) : 0L;
        BigDecimal idleFee = (req.idleFee() != null ? req.idleFee() : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal subtotal = energyCost.add(sessionFee).add(idleFee);
        BigDecimal tax = subtotal.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(tax).setScale(2, RoundingMode.HALF_UP);

        Instant now = Instant.now();
        PaymentRecord record = new PaymentRecord();
        record.setSessionId(req.sessionId());
        record.setBookingId(req.bookingId());
        record.setStationId(req.stationId());
        record.setUserId(req.userId());
        record.setInvoiceNumber("INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        record.setEnergyKwh(req.energyKwh());
        record.setPricePerKwh(req.pricePerKwh());
        record.setEnergyCost(energyCost);
        record.setSessionFee(sessionFee);
        record.setIdleMinutes(idleMinutes);
        record.setIdleFee(idleFee);
        record.setTaxAmount(tax);
        record.setTotalAmount(total);
        record.setCurrency(req.currency() != null && !req.currency().isBlank() ? req.currency() : "USD");
        record.setStatus(PaymentStatus.PENDING);
        record.setGatewayProvider("EVGrid-SandboxPay");
        record.setGatewayIntentId(sandboxGateway.createSandboxIntentId());
        record.setIdempotencyKey(req.idempotencyKey());
        record.setCreatedAt(now);
        record.setUpdatedAt(now);

        PaymentRecord saved = paymentRepository.save(record);
        publishPaymentEvent(saved, "Invoice generated and sandbox PaymentIntent ready");
        return toView(saved);
    }

    @Transactional
    public PaymentView capturePayment(UUID paymentId, CapturePaymentRequest req) {
        PaymentRecord record = findOrThrow(paymentId);
        if (record.getStatus() == PaymentStatus.CAPTURED) {
            return toView(record);
        }
        if (record.getStatus() == PaymentStatus.REFUNDED) {
            throw new ConflictException("ALREADY_REFUNDED", "Refunded invoice cannot be captured.");
        }

        PaymentGatewaySandbox.SandboxChargeResult result = sandboxGateway.capture(
                record.getGatewayIntentId(),
                record.getTotalAmount(),
                record.getCurrency(),
                req.paymentMethodToken()
        );

        Instant now = Instant.now();
        record.setPaymentMethodToken(req.paymentMethodToken());
        record.setUpdatedAt(now);
        if (result.success()) {
            record.setStatus(PaymentStatus.CAPTURED);
            record.setFailureReason(null);
            record.setPaidAt(now);
        } else {
            record.setStatus(PaymentStatus.FAILED);
            record.setFailureReason(result.failureReason());
        }

        PaymentRecord saved = paymentRepository.save(record);
        publishPaymentEvent(saved, result.success()
                ? "Payment captured via sandbox gateway"
                : "Payment failed: " + result.failureReason());
        return toView(saved);
    }

    @Transactional
    public PaymentView refundPayment(UUID paymentId) {
        PaymentRecord record = findOrThrow(paymentId);
        if (record.getStatus() == PaymentStatus.REFUNDED) {
            return toView(record);
        }
        if (record.getStatus() != PaymentStatus.CAPTURED) {
            throw new ConflictException("CANNOT_REFUND", "Only CAPTURED payments can be refunded.");
        }
        record.setStatus(PaymentStatus.REFUNDED);
        record.setUpdatedAt(Instant.now());
        PaymentRecord saved = paymentRepository.save(record);
        publishPaymentEvent(saved, "Payment refunded to sandbox card");
        return toView(saved);
    }

    @Transactional(readOnly = true)
    public List<PaymentView> listPayments(String userId) {
        List<PaymentRecord> records = (userId != null && !userId.isBlank())
                ? paymentRepository.findByUserIdOrderByCreatedAtDesc(userId)
                : paymentRepository.findAllByOrderByCreatedAtDesc();
        return records.stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public PaymentView getPayment(UUID paymentId) {
        return toView(findOrThrow(paymentId));
    }

    @Transactional(readOnly = true)
    public PaymentAnalyticsSummary getAnalyticsSummary() {
        List<PaymentRecord> all = paymentRepository.findAll();
        long captured = all.stream().filter(p -> p.getStatus() == PaymentStatus.CAPTURED).count();
        long pending = all.stream().filter(p -> p.getStatus() == PaymentStatus.PENDING).count();
        long failed = all.stream().filter(p -> p.getStatus() == PaymentStatus.FAILED).count();
        long refunded = all.stream().filter(p -> p.getStatus() == PaymentStatus.REFUNDED).count();

        BigDecimal capturedRev = sumByStatus(all, PaymentStatus.CAPTURED);
        BigDecimal pendingAmt = sumByStatus(all, PaymentStatus.PENDING);
        BigDecimal refundedAmt = sumByStatus(all, PaymentStatus.REFUNDED);
        BigDecimal taxCollected = all.stream()
                .filter(p -> p.getStatus() == PaymentStatus.CAPTURED)
                .map(PaymentRecord::getTaxAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        return new PaymentAnalyticsSummary(
                all.size(),
                captured,
                pending,
                failed,
                refunded,
                capturedRev,
                pendingAmt,
                taxCollected,
                refundedAmt
        );
    }

    private BigDecimal sumByStatus(List<PaymentRecord> all, PaymentStatus status) {
        return all.stream()
                .filter(p -> p.getStatus() == status)
                .map(PaymentRecord::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private void publishPaymentEvent(PaymentRecord r, String message) {
        eventPublisher.publish(
                KafkaTopics.PAYMENT_EVENTS,
                r.getId().toString(),
                new PaymentEvent(
                        r.getId(),
                        r.getSessionId(),
                        r.getBookingId(),
                        r.getUserId(),
                        r.getStatus(),
                        r.getTotalAmount(),
                        r.getCurrency(),
                        r.getGatewayIntentId(),
                        message,
                        Instant.now()
                )
        );
    }

    private PaymentRecord findOrThrow(UUID paymentId) {
        return paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment record not found: " + paymentId));
    }

    private PaymentView toView(PaymentRecord r) {
        return new PaymentView(
                r.getId(),
                r.getSessionId(),
                r.getBookingId(),
                r.getStationId(),
                r.getUserId(),
                r.getInvoiceNumber(),
                r.getEnergyKwh(),
                r.getPricePerKwh(),
                r.getEnergyCost(),
                r.getSessionFee(),
                r.getIdleMinutes(),
                r.getIdleFee(),
                r.getTaxAmount(),
                r.getTotalAmount(),
                r.getCurrency(),
                r.getStatus(),
                r.getGatewayProvider(),
                r.getGatewayIntentId(),
                r.getPaymentMethodToken(),
                r.getFailureReason(),
                r.getCreatedAt(),
                r.getPaidAt()
        );
    }
}
