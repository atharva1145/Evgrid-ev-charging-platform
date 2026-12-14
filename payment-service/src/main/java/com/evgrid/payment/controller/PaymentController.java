package com.evgrid.payment.controller;

import com.evgrid.payment.dto.PaymentDtos.*;
import com.evgrid.payment.service.PaymentManagementService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@CrossOrigin(origins = "*")
public class PaymentController {

    private final PaymentManagementService paymentService;

    public PaymentController(PaymentManagementService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/intents")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentView createIntent(@Valid @RequestBody CreatePaymentIntentRequest request) {
        return paymentService.createIntent(request);
    }

    @PostMapping("/{paymentId}/capture")
    public PaymentView capturePayment(
            @PathVariable UUID paymentId,
            @Valid @RequestBody CapturePaymentRequest request) {
        return paymentService.capturePayment(paymentId, request);
    }

    @PostMapping("/{paymentId}/refund")
    public PaymentView refundPayment(@PathVariable UUID paymentId) {
        return paymentService.refundPayment(paymentId);
    }

    @GetMapping
    public List<PaymentView> listPayments(@RequestParam(required = false) String userId) {
        return paymentService.listPayments(userId);
    }

    @GetMapping("/{paymentId}")
    public PaymentView getPayment(@PathVariable UUID paymentId) {
        return paymentService.getPayment(paymentId);
    }

    @GetMapping("/analytics/summary")
    public PaymentAnalyticsSummary getAnalyticsSummary() {
        return paymentService.getAnalyticsSummary();
    }
}
