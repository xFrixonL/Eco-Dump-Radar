package com.ecodumpradar.common.event;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record MediaUploadedEvent(
        String mediaId,
        UUID reportId,
        String ownerId,
        String mediaUrl,
        Map<String, String> exifMetadata,
        String traceId,
        Instant occurredAt
) {
    public MediaUploadedEvent {
        exifMetadata = exifMetadata == null ? Map.of() : Map.copyOf(exifMetadata);
    }
}
