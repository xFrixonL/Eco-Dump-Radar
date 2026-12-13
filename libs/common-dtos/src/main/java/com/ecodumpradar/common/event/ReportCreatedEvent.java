package com.ecodumpradar.common.event;

import java.time.Instant;
import java.util.UUID;

public record ReportCreatedEvent(
        UUID reportId,
        UUID reporterId,
        double latitude,
        double longitude,
        String addressReference,
        String description,
        String imageUrl,
        String severity,
        String traceId,
        Instant occurredAt
) {}
