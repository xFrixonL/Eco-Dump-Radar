package com.ecodumpradar.common.event;

import java.time.Instant;
import java.util.UUID;

public record ReportCreatedEvent(
        UUID eventId,
        UUID reportId,
        UUID userId,
        double latitude,
        double longitude,
        String severity,
        String description,
        String traceId,
        Instant occurredAt
) {}
