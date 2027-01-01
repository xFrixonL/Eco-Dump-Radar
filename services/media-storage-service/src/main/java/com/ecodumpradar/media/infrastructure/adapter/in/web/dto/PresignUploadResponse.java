package com.ecodumpradar.media.infrastructure.adapter.in.web.dto;

import com.ecodumpradar.media.domain.model.MediaMetadata;

import java.time.Instant;

public record PresignUploadResponse(
        String mediaId,
        String objectKey,
        String uploadUrl,
        Instant expiresAt,
        MediaMetadata metadata
) {
}
