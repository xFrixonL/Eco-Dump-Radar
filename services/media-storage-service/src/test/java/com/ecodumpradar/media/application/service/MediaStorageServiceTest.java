package com.ecodumpradar.media.application.service;

import com.ecodumpradar.media.domain.model.MediaMetadata;
import com.ecodumpradar.media.domain.port.out.MediaMetadataRepositoryPort;
import com.ecodumpradar.media.domain.port.out.MediaObjectStoragePort;
import com.ecodumpradar.media.domain.port.out.MediaObjectStoragePort.PresignedUrl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MediaStorageServiceTest {

    @Mock
    private MediaMetadataRepositoryPort metadataRepository;

    @Mock
    private MediaObjectStoragePort objectStorage;

    private MediaStorageService mediaStorageService;

    @BeforeEach
    void setUp() {
        mediaStorageService = new MediaStorageService(metadataRepository, objectStorage);
    }

    @Test
    void presignUploadStoresPendingMetadataAndSanitizesObjectKey() throws Exception {
        Instant expiresAt = Instant.now().plusSeconds(900);
        when(objectStorage.createUploadUrl(anyString(), eq("image/jpeg")))
                .thenAnswer(invocation -> CompletableFuture.completedFuture(
                        new PresignedUrl("https://s3.example/upload", expiresAt)));
        when(metadataRepository.save(any(MediaMetadata.class)))
                .thenAnswer(invocation -> CompletableFuture.completedFuture(invocation.getArgument(0)));

        var result = mediaStorageService.presignUpload(new MediaStorageService.UploadCommand(
                "citizen-1",
                "..\\private photo.jpg",
                "image/jpeg",
                "A".repeat(64),
                -1.2,
                36.8
        )).get();

        assertEquals("PENDING", result.metadata().status());
        assertEquals("PENDING", result.metadata().validationStatus());
        assertEquals("a".repeat(64), result.metadata().expectedSha256());
        assertEquals("https://s3.example/upload", result.presignedUrl().url());
        assertEquals("private_photo.jpg", result.metadata().objectKey().substring(
                result.metadata().objectKey().lastIndexOf('/') + 1));
        assertNotNull(result.metadata().createdAt());
        verify(metadataRepository).save(any(MediaMetadata.class));
    }

    @Test
    void presignDownloadFailsWhenMetadataDoesNotExist() {
        when(metadataRepository.findById("missing"))
                .thenReturn(CompletableFuture.completedFuture(Optional.empty()));

        var future = mediaStorageService.presignDownload("missing", "citizen-1", false);

        assertThrows(java.util.concurrent.ExecutionException.class, future::get);
    }

    @Test
    void metadataAccessIsRestrictedToUploaderUnlessRequesterIsSuperAdmin() throws Exception {
        MediaMetadata metadata = new MediaMetadata(
                "media-1",
                "citizen-1",
                "media/media-1/photo.jpg",
                "photo.jpg",
                "image/jpeg",
                null,
                null,
                null,
                null,
                "PENDING",
                "PENDING",
                null,
                Instant.now(),
                null
        );
        when(metadataRepository.findById("media-1"))
                .thenReturn(CompletableFuture.completedFuture(Optional.of(metadata)));

        var unauthorized = mediaStorageService.getMetadata("media-1", "citizen-2", false);
        assertThrows(java.util.concurrent.ExecutionException.class, unauthorized::get);

        assertEquals(metadata, mediaStorageService.getMetadata("media-1", "admin-1", true).get());
    }
}
