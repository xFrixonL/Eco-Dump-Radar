package com.ecodumpradar.media.infrastructure.adapter.in.web;

import com.ecodumpradar.common.dto.ApiResponse;
import com.ecodumpradar.media.application.service.MediaStorageService;
import com.ecodumpradar.media.domain.model.MediaMetadata;
import com.ecodumpradar.media.infrastructure.adapter.in.web.dto.PresignDownloadResponse;
import com.ecodumpradar.media.infrastructure.adapter.in.web.dto.PresignUploadRequest;
import com.ecodumpradar.media.infrastructure.adapter.in.web.dto.PresignUploadResponse;
import com.ecodumpradar.security.SystemRole;
import com.ecodumpradar.security.jwt.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/v1/media")
public class MediaStorageController {

    private final MediaStorageService mediaStorageService;
    private final JwtService jwtService;

    public MediaStorageController(MediaStorageService mediaStorageService, JwtService jwtService) {
        this.mediaStorageService = mediaStorageService;
        this.jwtService = jwtService;
    }

    @PostMapping("/presign-upload")
    public CompletableFuture<ResponseEntity<ApiResponse<PresignUploadResponse>>> presignUpload(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @Valid @RequestBody PresignUploadRequest request) {
        String token = validateBearerToken(authorization);
        var command = new MediaStorageService.UploadCommand(
                jwtService.extractSubject(token),
                request.fileName(),
                request.contentType(),
                request.expectedSha256(),
                request.gpsLatitude(),
                request.gpsLongitude()
        );
        return mediaStorageService.presignUpload(command)
                .thenApply(upload -> {
                    PresignUploadResponse response = new PresignUploadResponse(
                            upload.metadata().mediaId(),
                            upload.metadata().objectKey(),
                            upload.presignedUrl().url(),
                            upload.presignedUrl().expiresAt(),
                            upload.metadata()
                    );
                    return ResponseEntity.status(HttpStatus.CREATED)
                            .body(ApiResponse.ok("Upload URL generated and media metadata created", response));
                });
    }

    @GetMapping("/{mediaId}/presign-download")
    public CompletableFuture<ResponseEntity<ApiResponse<PresignDownloadResponse>>> presignDownload(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable String mediaId) {
        String token = validateBearerToken(authorization);
        return mediaStorageService.presignDownload(
                mediaId,
                jwtService.extractSubject(token),
                isSuperAdmin(token))
                .thenApply(download -> ResponseEntity.ok(ApiResponse.ok(
                        "Download URL generated",
                        new PresignDownloadResponse(
                                download.presignedUrl().url(),
                                download.presignedUrl().expiresAt(),
                                download.metadata()
                        )
                )));
    }

    @GetMapping("/{mediaId}")
    public CompletableFuture<ResponseEntity<ApiResponse<MediaMetadata>>> getMetadata(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable String mediaId) {
        String token = validateBearerToken(authorization);
        return mediaStorageService.getMetadata(
                        mediaId,
                        jwtService.extractSubject(token),
                        isSuperAdmin(token))
                .thenApply(metadata -> ResponseEntity.ok(
                        ApiResponse.ok("Media metadata retrieved", metadata)));
    }

    private String validateBearerToken(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new SecurityException("A Bearer token is required");
        }
        String token = authorization.substring(7).trim();
        if (token.isEmpty() || !jwtService.isTokenValid(token)) {
            throw new SecurityException("Expired or invalid JWT token");
        }
        return token;
    }

    private boolean isSuperAdmin(String token) {
        return jwtService.hasRole(token, SystemRole.SUPER_ADMIN);
    }
}
