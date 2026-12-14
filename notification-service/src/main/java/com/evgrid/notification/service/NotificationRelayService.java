package com.evgrid.notification.service;

import com.evgrid.common.events.*;
import com.evgrid.common.infra.LocalDomainEvent;
import com.evgrid.common.model.BookingStatus;
import com.evgrid.common.model.PaymentStatus;
import com.evgrid.common.model.SessionStatus;
import com.evgrid.notification.domain.NotificationEntity;
import com.evgrid.notification.repository.NotificationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class NotificationRelayService {

    private static final Logger log = LoggerFactory.getLogger(NotificationRelayService.class);

    private final SimpMessagingTemplate messagingTemplate;
    private final NotificationRepository notificationRepository;
    private final TransactionTemplate requiresNewTx;

    public NotificationRelayService(
            SimpMessagingTemplate messagingTemplate,
            NotificationRepository notificationRepository,
            PlatformTransactionManager transactionManager) {
        this.messagingTemplate = messagingTemplate;
        this.notificationRepository = notificationRepository;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @EventListener
    public void onLocalEvent(LocalDomainEvent event) {
        switch (event.topic()) {
            case KafkaTopics.STATION_EVENTS -> {
                if (event.payload() instanceof ConnectorStatusChangedEvent e) handleStationEvent(e);
            }
            case KafkaTopics.BOOKING_EVENTS -> {
                if (event.payload() instanceof BookingEvent e) handleBookingEvent(e);
            }
            case KafkaTopics.SESSION_TELEMETRY -> {
                if (event.payload() instanceof TelemetryEvent e) handleTelemetryEvent(e);
            }
            case KafkaTopics.SESSION_EVENTS -> {
                if (event.payload() instanceof SessionLifecycleEvent e) handleSessionLifecycleEvent(e);
            }
            case KafkaTopics.PAYMENT_EVENTS -> {
                if (event.payload() instanceof PaymentEvent e) handlePaymentEvent(e);
            }
            default -> {}
        }
    }

    public void handleStationEvent(ConnectorStatusChangedEvent event) {
        messagingTemplate.convertAndSend("/topic/stations", event);
        recordAndBroadcast(
                "operator",
                "STATION",
                "Connector Status Updated",
                event.stationName() + " connector transitioned " + event.previousStatus() + " -> " + event.newStatus(),
                "INFO",
                event.stationId().toString()
        );
    }

    public void handleBookingEvent(BookingEvent event) {
        messagingTemplate.convertAndSend("/topic/bookings", event);
        String severity = switch (event.status()) {
            case EXPIRED, CANCELLED -> "WARNING";
            case CONFIRMED, ACTIVE -> "SUCCESS";
            default -> "INFO";
        };
        String title = event.status() == BookingStatus.HOLD
                ? "Slot Hold Acquired"
                : "Booking " + event.status();
        recordAndBroadcast(
                event.userId(),
                "BOOKING",
                title,
                event.message() + " (Slot " + event.slotStart() + ")",
                severity,
                event.bookingId().toString()
        );
    }

    public void handleTelemetryEvent(TelemetryEvent event) {
        messagingTemplate.convertAndSend("/topic/telemetry", event);
        messagingTemplate.convertAndSend("/topic/sessions/" + event.sessionId(), event);
    }

    public void handleSessionLifecycleEvent(SessionLifecycleEvent event) {
        messagingTemplate.convertAndSend("/topic/sessions", event);
        String severity = event.status() == SessionStatus.COMPLETED ? "SUCCESS" : "INFO";
        String msg = event.status() == SessionStatus.COMPLETED
                ? String.format("Charging completed: %.2f kWh delivered (Total %s %.2f)", event.totalEnergyKwh(), event.currency(), event.totalAmount())
                : "Charging session started on connector " + event.connectorId();
        recordAndBroadcast(
                event.userId(),
                "SESSION",
                "Session " + event.status(),
                msg,
                severity,
                event.sessionId().toString()
        );
    }

    public void handlePaymentEvent(PaymentEvent event) {
        messagingTemplate.convertAndSend("/topic/payments", event);
        String severity = switch (event.status()) {
            case FAILED -> "ERROR";
            case CAPTURED -> "SUCCESS";
            case REFUNDED -> "WARNING";
            default -> "INFO";
        };
        String title = event.status() == PaymentStatus.CAPTURED ? "Payment Captured" : "Payment " + event.status();
        recordAndBroadcast(
                event.userId(),
                "PAYMENT",
                title,
                event.message() + " (" + event.currency() + " " + event.amount() + ")",
                severity,
                event.paymentId().toString()
        );
    }

    public NotificationEvent recordAndBroadcast(
            String userId,
            String category,
            String title,
            String message,
            String severity,
            String referenceId) {
        NotificationEntity entity = new NotificationEntity();
        entity.setId(UUID.randomUUID());
        entity.setUserId(userId != null ? userId : "system");
        entity.setCategory(category);
        entity.setTitle(title);
        entity.setMessage(message);
        entity.setSeverity(severity);
        entity.setReferenceId(referenceId);
        entity.setCreatedAt(Instant.now());
        requiresNewTx.executeWithoutResult(status -> notificationRepository.save(entity));

        NotificationEvent dto = new NotificationEvent(
                entity.getId(),
                entity.getUserId(),
                entity.getCategory(),
                entity.getTitle(),
                entity.getMessage(),
                entity.getSeverity(),
                entity.getReferenceId(),
                entity.getCreatedAt()
        );
        messagingTemplate.convertAndSend("/topic/notifications", dto);
        return dto;
    }

    @Transactional(readOnly = true)
    public List<NotificationEntity> recentNotifications(String userId) {
        if (userId != null && !userId.isBlank()) {
            return notificationRepository.findTop50ByUserIdOrderByCreatedAtDesc(userId);
        }
        return notificationRepository.findTop50ByOrderByCreatedAtDesc();
    }

    @Service
    @ConditionalOnProperty(name = "evgrid.infra.mode", havingValue = "distributed")
    public static class KafkaNotificationConsumers {

        private final NotificationRelayService relayService;
        private final ObjectMapper objectMapper;

        public KafkaNotificationConsumers(NotificationRelayService relayService, ObjectMapper objectMapper) {
            this.relayService = relayService;
            this.objectMapper = objectMapper;
        }

        @KafkaListener(topics = KafkaTopics.STATION_EVENTS, groupId = "evgrid-notification-service")
        public void consumeStation(String json) {
            try {
                relayService.handleStationEvent(objectMapper.readValue(json, ConnectorStatusChangedEvent.class));
            } catch (Exception e) {
                log.error("Station event parse failed: {}", e.getMessage());
            }
        }

        @KafkaListener(topics = KafkaTopics.BOOKING_EVENTS, groupId = "evgrid-notification-service")
        public void consumeBooking(String json) {
            try {
                relayService.handleBookingEvent(objectMapper.readValue(json, BookingEvent.class));
            } catch (Exception e) {
                log.error("Booking event parse failed: {}", e.getMessage());
            }
        }

        @KafkaListener(topics = KafkaTopics.SESSION_TELEMETRY, groupId = "evgrid-notification-service")
        public void consumeTelemetry(String json) {
            try {
                relayService.handleTelemetryEvent(objectMapper.readValue(json, TelemetryEvent.class));
            } catch (Exception e) {
                log.error("Telemetry event parse failed: {}", e.getMessage());
            }
        }

        @KafkaListener(topics = KafkaTopics.SESSION_EVENTS, groupId = "evgrid-notification-service")
        public void consumeSession(String json) {
            try {
                relayService.handleSessionLifecycleEvent(objectMapper.readValue(json, SessionLifecycleEvent.class));
            } catch (Exception e) {
                log.error("Session event parse failed: {}", e.getMessage());
            }
        }

        @KafkaListener(topics = KafkaTopics.PAYMENT_EVENTS, groupId = "evgrid-notification-service")
        public void consumePayment(String json) {
            try {
                relayService.handlePaymentEvent(objectMapper.readValue(json, PaymentEvent.class));
            } catch (Exception e) {
                log.error("Payment event parse failed: {}", e.getMessage());
            }
        }
    }
}
