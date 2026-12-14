package com.evgrid.common.events;

import java.time.Instant;
import java.util.UUID;

public record NotificationEvent(
        UUID id,
        String userId,
        String category,
        String title,
        String message,
        String severity,
        String referenceId,
        Instant createdAt
) {}
