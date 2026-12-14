package com.evgrid.notification.repository;

import com.evgrid.notification.domain.NotificationEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {
    List<NotificationEntity> findTop50ByOrderByCreatedAtDesc();
    List<NotificationEntity> findTop50ByUserIdOrderByCreatedAtDesc(String userId);
}
