package com.ecodumpradar.report.command.domain.port.out;

import com.ecodumpradar.report.command.domain.model.WasteReport;

public interface ReportRepositoryPort {
    WasteReport saveWithOutbox(WasteReport report);
}