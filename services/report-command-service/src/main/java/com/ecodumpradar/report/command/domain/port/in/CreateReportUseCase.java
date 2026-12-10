package com.ecodumpradar.report.command.domain.port.in;

import com.ecodumpradar.report.command.domain.model.ReportSeverity;
import com.ecodumpradar.report.command.domain.model.WasteReport;

import java.util.UUID;

public interface CreateReportUseCase {

    record CreateReportCommand(
        UUID reporterId,
        String reporterEmail,
        double latitude,
        double longitude,
        String addressReference,
        String description,
        String imageUrl,
        ReportSeverity severity
    ) {}

    WasteReport createReport(CreateReportCommand command);
}