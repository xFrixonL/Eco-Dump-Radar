package com.ecodumpradar.common.dto;

import java.time.Instant;

public record ErrorResponse(
        int status,
        String error,
        String message,
        String path,
        String traceId,
        Instant timestamp
) {
    public static ErrorResponse of(int status, String error, String message, String path, String traceId) {
        return new ErrorResponse(status, error, message, path, traceId, Instant.now());
    }
}
