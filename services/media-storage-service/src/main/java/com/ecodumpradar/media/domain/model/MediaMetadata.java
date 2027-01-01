package com.ecodumpradar.media.domain.model;

import java.time.Instant;

public record MediaMetadata(
        String mediaId,
        String ownerId,
        String objectKey,
        String originalFileName,
        String contentType,
        String expectedSha256,
        String sha256,
        Double gpsLatitude,
        Double gpsLongitude,
        String status,
        String validationStatus,
        String validationMessage,
        Instant createdAt,
        Instant validatedAt
) {
}
