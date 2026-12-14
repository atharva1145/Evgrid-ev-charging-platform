package com.evgrid.common.outbox;

import com.evgrid.common.events.KafkaTopics;
import com.evgrid.common.infra.EventPublisher;
import com.evgrid.common.infra.LocalDomainEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Primary;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Primary
public class OutboxEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxEventPublisher.class);

    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final Optional<KafkaTemplate<String, String>> kafkaTemplate;
    private final TransactionTemplate requiresNewTx;
    private final String infraMode;

    public OutboxEventPublisher(
            OutboxEventRepository outboxRepository,
            ObjectMapper objectMapper,
            ApplicationEventPublisher applicationEventPublisher,
            Optional<KafkaTemplate<String, String>> kafkaTemplate,
            PlatformTransactionManager transactionManager,
            @Value("${evgrid.infra.mode:local}") String infraMode) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
        this.applicationEventPublisher = applicationEventPublisher;
        this.kafkaTemplate = kafkaTemplate;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.infraMode = infraMode;
    }

    @Override
    public void publish(String topic, String key, Object payload) {
        // High-frequency live telemetry streams directly without bloating the transactional outbox table
        if (KafkaTopics.SESSION_TELEMETRY.equals(topic)) {
            dispatchDirect(topic, key, payload);
            return;
        }

        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize outbox payload for topic {}: {}", topic, e.getMessage(), e);
            return;
        }

        OutboxEvent event = new OutboxEvent();
        event.setTopic(topic);
        event.setEventKey(key != null ? key : UUID.randomUUID().toString());
        event.setEventType(payload.getClass().getName());
        event.setPayloadJson(json);
        event.setStatus(OutboxStatus.PENDING);
        event.setCreatedAt(Instant.now());
        OutboxEvent saved = outboxRepository.save(event);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatchOutboxRecord(saved.getId(), topic, event.getEventKey(), payload, json);
                }
            });
        } else {
            dispatchOutboxRecord(saved.getId(), topic, event.getEventKey(), payload, json);
        }
    }

    @Scheduled(fixedDelay = 3000)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void relayPendingEvents() {
        List<OutboxEvent> pending = outboxRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        for (OutboxEvent item : pending) {
            try {
                Class<?> clazz = Class.forName(item.getEventType());
                Object payload = objectMapper.readValue(item.getPayloadJson(), clazz);
                dispatchDirect(item.getTopic(), item.getEventKey(), payload);
                item.setStatus(OutboxStatus.PUBLISHED);
                item.setPublishedAt(Instant.now());
                item.setLastError(null);
                outboxRepository.save(item);
            } catch (Exception ex) {
                int retries = item.getRetryCount() + 1;
                item.setRetryCount(retries);
                item.setLastError(ex.getMessage() != null && ex.getMessage().length() > 450
                        ? ex.getMessage().substring(0, 450) : ex.getMessage());
                if (retries >= 5) {
                    item.setStatus(OutboxStatus.FAILED);
                }
                outboxRepository.save(item);
            }
        }
    }

    private void dispatchOutboxRecord(UUID outboxId, String topic, String key, Object payload, String json) {
        try {
            if ("distributed".equalsIgnoreCase(infraMode) && kafkaTemplate.isPresent()) {
                kafkaTemplate.get().send(topic, key, json);
            } else {
                applicationEventPublisher.publishEvent(new LocalDomainEvent(topic, key, payload));
            }
            markPublished(outboxId);
        } catch (Exception ex) {
            log.warn("Immediate outbox dispatch failed for {} (will retry via scheduler): {}", outboxId, ex.getMessage());
        }
    }

    private void markPublished(UUID outboxId) {
        requiresNewTx.executeWithoutResult(status -> outboxRepository.findById(outboxId).ifPresent(item -> {
            if (item.getStatus() == OutboxStatus.PENDING) {
                item.setStatus(OutboxStatus.PUBLISHED);
                item.setPublishedAt(Instant.now());
                outboxRepository.save(item);
            }
        }));
    }

    private void dispatchDirect(String topic, String key, Object payload) {
        if ("distributed".equalsIgnoreCase(infraMode) && kafkaTemplate.isPresent()) {
            try {
                kafkaTemplate.get().send(topic, key, objectMapper.writeValueAsString(payload));
            } catch (JsonProcessingException e) {
                log.error("Failed to serialize telemetry for topic {}: {}", topic, e.getMessage());
            }
        } else {
            applicationEventPublisher.publishEvent(new LocalDomainEvent(topic, key, payload));
        }
    }
}
