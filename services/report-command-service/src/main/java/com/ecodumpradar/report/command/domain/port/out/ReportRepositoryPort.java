package com.ecodumpradar.report.command.domain.port.out;

import com.ecodumpradar.report.command.domain.model.WasteReport;

import java.util.List;

public interface ReportRepositoryPort {
    WasteReport saveWithOutbox(WasteReport report);
    List<WasteReport> findAll();
}