package com.ecodumpradar.media.domain.port.out;

import com.ecodumpradar.media.domain.model.MediaMetadata;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public interface MediaMetadataRepositoryPort {

    CompletableFuture<MediaMetadata> save(MediaMetadata metadata);

    CompletableFuture<Optional<MediaMetadata>> findById(String mediaId);
}
