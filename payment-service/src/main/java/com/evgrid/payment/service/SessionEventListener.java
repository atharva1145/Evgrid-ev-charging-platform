package com.evgrid.payment.service;

import com.evgrid.common.events.KafkaTopics;
import com.evgrid.common.events.SessionLifecycleEvent;
import com.evgrid.common.infra.LocalDomainEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class SessionEventListener {

    private static final Logger log = LoggerFactory.getLogger(SessionEventListener.class);
    private final PaymentManagementService paymentService;
    private final ObjectMapper objectMapper;

    public SessionEventListener(PaymentManagementService paymentService, ObjectMapper objectMapper) {
        this.paymentService = paymentService;
        this.objectMapper = objectMapper;
    }

    @EventListener
    public void onLocalDomainEvent(LocalDomainEvent event) {
        if (KafkaTopics.SESSION_EVENTS.equals(event.topic()) && event.payload() instanceof SessionLifecycleEvent lifecycleEvent) {
            paymentService.createInvoiceForSession(lifecycleEvent);
        }
    }

    @Component
    @ConditionalOnProperty(name = "evgrid.infra.mode", havingValue = "distributed")
    public static class KafkaSessionConsumer {
        private final PaymentManagementService paymentService;
        private final ObjectMapper objectMapper;

        public KafkaSessionConsumer(PaymentManagementService paymentService, ObjectMapper objectMapper) {
            this.paymentService = paymentService;
            this.objectMapper = objectMapper;
        }

        @KafkaListener(topics = KafkaTopics.SESSION_EVENTS, groupId = "evgrid-payment-service")
        public void onSessionEvent(String payload) {
            try {
                SessionLifecycleEvent event = objectMapper.readValue(payload, SessionLifecycleEvent.class);
                paymentService.createInvoiceForSession(event);
            } catch (Exception e) {
                log.error("Failed to process session lifecycle event in payment-service: {}", e.getMessage());
            }
        }
    }
}
