package com.ecodumpradar.media.infrastructure.adapter.in.web.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PresignUploadRequest(
        @NotBlank @Size(max = 255) String fileName,
        @NotBlank @Pattern(regexp = "^image/[A-Za-z0-9.+-]+$") String contentType,
        @Pattern(regexp = "(?i)^[a-f0-9]{64}$") String expectedSha256,
        @DecimalMin("-90.0") @DecimalMax("90.0") Double gpsLatitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") Double gpsLongitude
) {

    @AssertTrue(message = "GPS latitude and longitude must be provided together")
    public boolean isGpsCoordinatesConsistent() {
        return (gpsLatitude == null) == (gpsLongitude == null);
    }
}
