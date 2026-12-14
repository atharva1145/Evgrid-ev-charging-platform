package com.evgrid.common.outbox;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    List<OutboxEvent> findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus status);
    List<OutboxEvent> findTop50ByOrderByCreatedAtDesc();
    long countByStatus(OutboxStatus status);
}
