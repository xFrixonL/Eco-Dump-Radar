package com.ecodumpradar.report.command.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
@AllArgsConstructor
public class WasteReport {
    private final UUID id;
    private final UUID reporterId;
    private final String reporterEmail;
    private final double latitude;
    private final double longitude;
    private final String addressReference;
    private final String description;
    private final String imageUrl;
    private final ReportSeverity severity;
    private final String status;
    private final Instant createdAt;
}