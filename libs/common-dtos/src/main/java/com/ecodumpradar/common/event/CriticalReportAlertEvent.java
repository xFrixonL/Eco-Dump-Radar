package com.ecodumpradar.common.event;

import java.time.Instant;
import java.util.UUID;

public record CriticalReportAlertEvent(
        UUID reportId,
        String severity,
        String description,
        double latitude,
        double longitude,
        String traceId,
        Instant occurredAt
) {}
