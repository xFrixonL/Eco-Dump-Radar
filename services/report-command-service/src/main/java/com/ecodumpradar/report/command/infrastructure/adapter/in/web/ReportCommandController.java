package com.ecodumpradar.report.command.infrastructure.adapter.in.web;

import com.ecodumpradar.common.dto.ApiResponse;
import com.ecodumpradar.report.command.domain.model.WasteReport;
import com.ecodumpradar.report.command.domain.port.in.CreateReportUseCase;
import com.ecodumpradar.report.command.domain.port.in.CreateReportUseCase.CreateReportCommand;
import com.ecodumpradar.report.command.infrastructure.adapter.in.web.dto.CreateReportRequest;
import com.ecodumpradar.security.jwt.JwtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportCommandController {

    private final CreateReportUseCase createReportUseCase;
    private final JwtService jwtService;

    @PostMapping
    public ResponseEntity<ApiResponse<WasteReport>> createReport(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @Valid @RequestBody CreateReportRequest request) {

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            throw new SecurityException("Missing or invalid Authorization header");
        }

        String token = authHeader.substring(7);
        if (!jwtService.isTokenValid(token)) {
            throw new SecurityException("Expired or invalid JWT token");
        }

        UUID reporterId = UUID.fromString(jwtService.extractSubject(token));
        String reporterEmail = jwtService.extractEmail(token);

        CreateReportCommand command = new CreateReportCommand(
                reporterId,
                reporterEmail != null ? reporterEmail : "unknown@ecodumpradar.com",
                request.latitude(),
                request.longitude(),
                request.addressReference(),
                request.description(),
                request.imageUrl(),
                request.severity()
        );

        WasteReport created = createReportUseCase.createReport(command);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Waste report created and queued via Outbox", created));
    }
}