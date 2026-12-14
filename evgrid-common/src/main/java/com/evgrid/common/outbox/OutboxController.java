package com.evgrid.common.outbox;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/outbox")
@CrossOrigin(origins = "*")
public class OutboxController {

    private final OutboxEventRepository outboxRepository;

    public OutboxController(OutboxEventRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    @GetMapping
    public Map<String, Object> inspectOutbox() {
        List<OutboxEvent> recent = outboxRepository.findTop50ByOrderByCreatedAtDesc();
        return Map.of(
                "pendingCount", outboxRepository.countByStatus(OutboxStatus.PENDING),
                "publishedCount", outboxRepository.countByStatus(OutboxStatus.PUBLISHED),
                "failedCount", outboxRepository.countByStatus(OutboxStatus.FAILED),
                "recentEvents", recent
        );
    }
}
