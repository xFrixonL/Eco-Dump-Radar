package com.ecodumpradar.report.command.infrastructure.adapter.out.persistence;

import com.ecodumpradar.report.command.domain.model.WasteReport;
import com.ecodumpradar.report.command.domain.port.out.ReportRepositoryPort;
import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.entity.OutboxEventEntity;
import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.entity.WasteReportEntity;
import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.repository.JpaOutboxEventRepository;
import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.repository.JpaWasteReportRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ReportPersistenceAdapter implements ReportRepositoryPort {

    private final JpaWasteReportRepository reportRepository;
    private final JpaOutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public WasteReport saveWithOutbox(WasteReport report) {
        WasteReportEntity entity = WasteReportEntity.builder()
                .id(report.getId())
                .reporterId(report.getReporterId())
                .reporterEmail(report.getReporterEmail())
                .latitude(report.getLatitude())
                .longitude(report.getLongitude())
                .addressReference(report.getAddressReference())
                .description(report.getDescription())
                .imageUrl(report.getImageUrl())
                .severity(report.getSeverity())
                .status(report.getStatus())
                .createdAt(report.getCreatedAt())
                .build();

        reportRepository.save(entity);

        String payloadJson = serializeReportEvent(report);

        OutboxEventEntity outboxEvent = OutboxEventEntity.builder()
                .aggregateType("WASTE_REPORT")
                .aggregateId(report.getId().toString())
                .eventType("REPORT_CREATED")
                .payload(payloadJson)
                .published(false)
                .createdAt(Instant.now())
                .build();

        outboxRepository.save(outboxEvent);

        return report;
    }

    private String serializeReportEvent(WasteReport report) {
        try {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("eventType", "REPORT_CREATED");
            event.put("reportId", report.getId().toString());
            event.put("reporterId", report.getReporterId().toString());
            event.put("reporterEmail", report.getReporterEmail());
            event.put("latitude", report.getLatitude());
            event.put("longitude", report.getLongitude());
            event.put("addressReference", report.getAddressReference());
            event.put("description", report.getDescription());
            event.put("severity", report.getSeverity().name());
            event.put("status", report.getStatus());
            event.put("occurredAt", report.getCreatedAt().toString());
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize REPORT_CREATED event payload", e);
        }
    }
}