package com.ecodumpradar.media.infrastructure.adapter.out.storage;

import com.ecodumpradar.media.domain.port.out.MediaObjectStoragePort;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Component
public class S3PresignedMediaAdapter implements MediaObjectStoragePort {

    private final S3Presigner s3Presigner;
    private final Executor awsIoExecutor;
    private final String bucketName;
    private final Duration presignDuration;

    public S3PresignedMediaAdapter(
            S3Presigner s3Presigner,
            Executor awsIoExecutor,
            @Value("${media.bucket}") String bucketName,
            @Value("${media.presign-duration:15m}") Duration presignDuration) {
        this.s3Presigner = s3Presigner;
        this.awsIoExecutor = awsIoExecutor;
        this.bucketName = bucketName;
        this.presignDuration = presignDuration;
    }

    @Override
    @CircuitBreaker(name = "syncExternalApi")
    @Retry(name = "syncExternalApi")
    @TimeLimiter(name = "syncExternalApi")
    public CompletableFuture<PresignedUrl> createUploadUrl(String objectKey, String contentType) {
        return CompletableFuture.supplyAsync(() -> {
            var request = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(objectKey)
                    .contentType(contentType)
                    .build();
            var presignedRequest = s3Presigner.presignPutObject(PutObjectPresignRequest.builder()
                    .signatureDuration(presignDuration)
                    .putObjectRequest(request)
                    .build());
            return new PresignedUrl(presignedRequest.url().toString(), presignedRequest.expiration());
        }, awsIoExecutor);
    }

    @Override
    @CircuitBreaker(name = "syncExternalApi")
    @Retry(name = "syncExternalApi")
    @TimeLimiter(name = "syncExternalApi")
    public CompletableFuture<PresignedUrl> createDownloadUrl(String objectKey) {
        return CompletableFuture.supplyAsync(() -> {
            var request = GetObjectRequest.builder()
                    .bucket(bucketName)
                    .key(objectKey)
                    .build();
            var presignedRequest = s3Presigner.presignGetObject(GetObjectPresignRequest.builder()
                    .signatureDuration(presignDuration)
                    .getObjectRequest(request)
                    .build());
            return new PresignedUrl(presignedRequest.url().toString(), presignedRequest.expiration());
        }, awsIoExecutor);
    }
}
