package com.ecodumpradar.report.command.application.service;

import com.ecodumpradar.report.command.domain.model.ReportSeverity;
import com.ecodumpradar.report.command.domain.model.WasteReport;
import com.ecodumpradar.report.command.domain.port.in.CreateReportUseCase.CreateReportCommand;
import com.ecodumpradar.report.command.domain.port.out.ReportRepositoryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreateReportServiceTest {

    @Mock
    private ReportRepositoryPort reportRepositoryPort;

    @InjectMocks
    private CreateReportService createReportService;

    @Test
    void shouldDefaultSeverityToMediumAndInitializeStatus() {
        when(reportRepositoryPort.saveWithOutbox(any(WasteReport.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CreateReportCommand command = new CreateReportCommand(
                UUID.randomUUID(),
                "citizen@ecodumpradar.com",
                -0.1807,
                -78.4678,
                "Av. Patria, Quito",
                "Accumulated plastic waste",
                null,
                null
        );

        WasteReport created = createReportService.createReport(command);

        assertNotNull(created.getId());
        assertEquals(ReportSeverity.MEDIUM, created.getSeverity());
        assertEquals("PENDING_CLASSIFICATION", created.getStatus());
        verify(reportRepositoryPort, times(1)).saveWithOutbox(any(WasteReport.class));
    }
}