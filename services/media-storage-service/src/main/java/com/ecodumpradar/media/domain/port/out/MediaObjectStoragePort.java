package com.ecodumpradar.media.domain.port.out;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;

public interface MediaObjectStoragePort {

    CompletableFuture<PresignedUrl> createUploadUrl(String objectKey, String contentType);

    CompletableFuture<PresignedUrl> createDownloadUrl(String objectKey);

    record PresignedUrl(String url, Instant expiresAt) {
    }
}
