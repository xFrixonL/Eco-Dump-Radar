package com.ecodumpradar.report.command.domain.port.in;

import com.ecodumpradar.report.command.domain.model.WasteReport;

import java.util.List;

public interface GetReportsUseCase {
    List<WasteReport> getAllReports();
}