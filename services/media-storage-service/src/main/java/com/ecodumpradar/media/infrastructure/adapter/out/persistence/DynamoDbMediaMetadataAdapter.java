package com.ecodumpradar.media.infrastructure.adapter.out.persistence;

import com.ecodumpradar.media.domain.model.MediaMetadata;
import com.ecodumpradar.media.domain.port.out.MediaMetadataRepositoryPort;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Repository
public class DynamoDbMediaMetadataAdapter implements MediaMetadataRepositoryPort {

    private final DynamoDbClient dynamoDbClient;
    private final Executor awsIoExecutor;
    private final String tableName;

    public DynamoDbMediaMetadataAdapter(
            DynamoDbClient dynamoDbClient,
            Executor awsIoExecutor,
            @Value("${media.metadata-table}") String tableName) {
        this.dynamoDbClient = dynamoDbClient;
        this.awsIoExecutor = awsIoExecutor;
        this.tableName = tableName;
    }

    @Override
    @CircuitBreaker(name = "syncExternalApi")
    @Retry(name = "syncExternalApi")
    @TimeLimiter(name = "syncExternalApi")
    public CompletableFuture<MediaMetadata> save(MediaMetadata metadata) {
        return CompletableFuture.supplyAsync(() -> {
            dynamoDbClient.putItem(PutItemRequest.builder()
                    .tableName(tableName)
                    .item(toItem(metadata))
                    .build());
            return metadata;
        }, awsIoExecutor);
    }

    @Override
    @CircuitBreaker(name = "syncExternalApi")
    @Retry(name = "syncExternalApi")
    @TimeLimiter(name = "syncExternalApi")
    public CompletableFuture<Optional<MediaMetadata>> findById(String mediaId) {
        return CompletableFuture.supplyAsync(() -> {
            Map<String, AttributeValue> item = dynamoDbClient.getItem(GetItemRequest.builder()
                    .tableName(tableName)
                    .key(Map.of("mediaId", stringValue(mediaId)))
                    .consistentRead(true)
                    .build())
                    .item();
            return item.isEmpty() ? Optional.empty() : Optional.of(fromItem(item));
        }, awsIoExecutor);
    }

    private Map<String, AttributeValue> toItem(MediaMetadata metadata) {
        Map<String, AttributeValue> item = new HashMap<>();
        putString(item, "mediaId", metadata.mediaId());
        putString(item, "ownerId", metadata.ownerId());
        putString(item, "objectKey", metadata.objectKey());
        putString(item, "originalFileName", metadata.originalFileName());
        putString(item, "contentType", metadata.contentType());
        putString(item, "expectedSha256", metadata.expectedSha256());
        putString(item, "sha256", metadata.sha256());
        putNumber(item, "gpsLatitude", metadata.gpsLatitude());
        putNumber(item, "gpsLongitude", metadata.gpsLongitude());
        putString(item, "status", metadata.status());
        putString(item, "validationStatus", metadata.validationStatus());
        putString(item, "validationMessage", metadata.validationMessage());
        putString(item, "createdAt", metadata.createdAt().toString());
        putString(item, "validatedAt", metadata.validatedAt() == null ? null : metadata.validatedAt().toString());
        return item;
    }

    private MediaMetadata fromItem(Map<String, AttributeValue> item) {
        return new MediaMetadata(
                string(item, "mediaId"),
                string(item, "ownerId"),
                string(item, "objectKey"),
                string(item, "originalFileName"),
                string(item, "contentType"),
                string(item, "expectedSha256"),
                string(item, "sha256"),
                number(item, "gpsLatitude"),
                number(item, "gpsLongitude"),
                string(item, "status"),
                string(item, "validationStatus"),
                string(item, "validationMessage"),
                Instant.parse(string(item, "createdAt")),
                item.containsKey("validatedAt") ? Instant.parse(string(item, "validatedAt")) : null
        );
    }

    private void putString(Map<String, AttributeValue> item, String name, String value) {
        if (value != null) {
            item.put(name, stringValue(value));
        }
    }

    private void putNumber(Map<String, AttributeValue> item, String name, Double value) {
        if (value != null) {
            item.put(name, AttributeValue.builder().n(value.toString()).build());
        }
    }

    private AttributeValue stringValue(String value) {
        return AttributeValue.builder().s(value).build();
    }

    private String string(Map<String, AttributeValue> item, String name) {
        AttributeValue value = item.get(name);
        return value == null ? null : value.s();
    }

    private Double number(Map<String, AttributeValue> item, String name) {
        AttributeValue value = item.get(name);
        return value == null ? null : Double.valueOf(value.n());
    }
}
