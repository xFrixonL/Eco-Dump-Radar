package com.ecodumpradar.report.command.application.service;

import com.ecodumpradar.report.command.domain.model.ReportSeverity;
import com.ecodumpradar.report.command.domain.model.WasteReport;
import com.ecodumpradar.report.command.domain.port.in.CreateReportUseCase;
import com.ecodumpradar.report.command.domain.port.in.GetReportsUseCase;
import com.ecodumpradar.report.command.domain.port.out.ReportRepositoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CreateReportService implements CreateReportUseCase, GetReportsUseCase {

    private final ReportRepositoryPort reportRepositoryPort;

    @Override
    public WasteReport createReport(CreateReportCommand command) {
        WasteReport newReport = WasteReport.builder()
                .id(UUID.randomUUID())
                .reporterId(command.reporterId())
                .reporterEmail(command.reporterEmail())
                .latitude(command.latitude())
                .longitude(command.longitude())
                .addressReference(command.addressReference())
                .description(command.description())
                .imageUrl(command.imageUrl())
                .severity(command.severity() != null ? command.severity() : ReportSeverity.MEDIUM)
                .status("PENDING_CLASSIFICATION")
                .createdAt(Instant.now())
                .build();

        return reportRepositoryPort.saveWithOutbox(newReport);
    }

    @Override
    public List<WasteReport> getAllReports() {
        return reportRepositoryPort.findAll();
    }
}