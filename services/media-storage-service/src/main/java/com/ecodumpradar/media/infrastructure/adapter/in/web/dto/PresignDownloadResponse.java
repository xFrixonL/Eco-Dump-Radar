package com.ecodumpradar.media.infrastructure.adapter.in.web.dto;

import com.ecodumpradar.media.domain.model.MediaMetadata;

import java.time.Instant;

public record PresignDownloadResponse(
        String downloadUrl,
        Instant expiresAt,
        MediaMetadata metadata
) {
}
