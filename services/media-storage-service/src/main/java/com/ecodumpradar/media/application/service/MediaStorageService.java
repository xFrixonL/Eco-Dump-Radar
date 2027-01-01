package com.ecodumpradar.media.application.service;

import com.ecodumpradar.media.domain.model.MediaMetadata;
import com.ecodumpradar.media.domain.port.out.MediaMetadataRepositoryPort;
import com.ecodumpradar.media.domain.port.out.MediaObjectStoragePort;
import com.ecodumpradar.media.domain.port.out.MediaObjectStoragePort.PresignedUrl;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
public class MediaStorageService {

    private final MediaMetadataRepositoryPort metadataRepository;
    private final MediaObjectStoragePort objectStorage;

    public MediaStorageService(
            MediaMetadataRepositoryPort metadataRepository,
            MediaObjectStoragePort objectStorage) {
        this.metadataRepository = metadataRepository;
        this.objectStorage = objectStorage;
    }

    public CompletableFuture<UploadPresign> presignUpload(UploadCommand command) {
        String mediaId = UUID.randomUUID().toString();
        String originalFileName = command.fileName().trim();
        String safeFileName = originalFileName.replace('\\', '/');
        safeFileName = safeFileName.substring(safeFileName.lastIndexOf('/') + 1)
                .replaceAll("[^A-Za-z0-9._-]", "_");
        if (safeFileName.isBlank() || safeFileName.equals(".") || safeFileName.equals("..")) {
            safeFileName = "upload";
        }
        String objectKey = "media/" + mediaId + "/" + safeFileName;

        return objectStorage.createUploadUrl(objectKey, command.contentType())
                .thenCompose(presignedUrl -> {
                    Instant now = Instant.now();
                    MediaMetadata metadata = new MediaMetadata(
                            mediaId,
                            command.ownerId(),
                            objectKey,
                            originalFileName,
                            command.contentType(),
                            command.expectedSha256() == null
                                    ? null
                                    : command.expectedSha256().toLowerCase(Locale.ROOT),
                            null,
                            command.gpsLatitude(),
                            command.gpsLongitude(),
                            "PENDING",
                            "PENDING",
                            null,
                            now,
                            null
                    );
                    return metadataRepository.save(metadata)
                            .thenApply(saved -> new UploadPresign(saved, presignedUrl));
                });
    }

    public CompletableFuture<DownloadPresign> presignDownload(
            String mediaId,
            String requesterId,
            boolean superAdmin) {
        return findAuthorizedMetadata(mediaId, requesterId, superAdmin)
                .thenCompose(metadata -> objectStorage.createDownloadUrl(metadata.objectKey())
                        .thenApply(presignedUrl -> new DownloadPresign(metadata, presignedUrl)));
    }

    public CompletableFuture<MediaMetadata> getMetadata(
            String mediaId,
            String requesterId,
            boolean superAdmin) {
        return findAuthorizedMetadata(mediaId, requesterId, superAdmin);
    }

    private CompletableFuture<MediaMetadata> findAuthorizedMetadata(
            String mediaId,
            String requesterId,
            boolean superAdmin) {
        return metadataRepository.findById(mediaId)
                .thenApply(optionalMetadata -> {
                    MediaMetadata metadata = optionalMetadata.orElseThrow(
                            () -> new NoSuchElementException("Media not found: " + mediaId));
                    if (!superAdmin && !metadata.ownerId().equals(requesterId)) {
                        throw new SecurityException("You are not authorized to access this media");
                    }
                    return metadata;
                });
    }

    public record UploadCommand(
            String ownerId,
            String fileName,
            String contentType,
            String expectedSha256,
            Double gpsLatitude,
            Double gpsLongitude
    ) {
    }

    public record UploadPresign(MediaMetadata metadata, PresignedUrl presignedUrl) {
    }

    public record DownloadPresign(MediaMetadata metadata, PresignedUrl presignedUrl) {
    }
}
