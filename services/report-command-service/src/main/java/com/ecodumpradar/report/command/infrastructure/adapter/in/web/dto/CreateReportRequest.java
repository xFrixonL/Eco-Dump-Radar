package com.ecodumpradar.report.command.infrastructure.adapter.in.web.dto;

import com.ecodumpradar.report.command.domain.model.ReportSeverity;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateReportRequest(
    @NotNull(message = "Latitude is required")
    @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
    @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
    Double latitude,

    @NotNull(message = "Longitude is required")
    @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
    @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
    Double longitude,

    @NotBlank(message = "Address reference is required")
    String addressReference,

    @NotBlank(message = "Description is required")
    String description,

    String imageUrl,

    ReportSeverity severity
) {}