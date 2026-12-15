package com.ecodumpradar.report.command.infrastructure.adapter.out.messaging;

import com.ecodumpradar.common.event.ReportCreatedEvent;
import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.entity.OutboxEventEntity;
import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.repository.JpaOutboxEventRepository;
import com.ecodumpradar.report.command.infrastructure.config.RabbitMqConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.kafka.core.KafkaTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxMessageRelayerTest {

    @Mock
    private JpaOutboxEventRepository outboxRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private KafkaTemplate<String, ReportCreatedEvent> kafkaTemplate;

    @Test
    void publishesReportCreatedEventToKafkaAndPreservesRabbitNotification() throws Exception {
        UUID eventId = UUID.randomUUID();
        UUID reportId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-01-02T03:04:05Z");
        String payload = """
                {
                  "eventId": "%s",
                  "reportId": "%s",
                  "userId": "%s",
                  "reporterEmail": "citizen@example.com",
                  "latitude": -0.1807,
                  "longitude": -78.4678,
                  "severity": "HIGH",
                  "description": "Debris on sidewalk",
                  "traceId": "trace-123",
                  "occurredAt": "%s"
                }
                """.formatted(eventId, reportId, userId, occurredAt);
        OutboxEventEntity outboxEvent = OutboxEventEntity.builder()
                .id(UUID.randomUUID())
                .aggregateType("WASTE_REPORT")
                .aggregateId(reportId.toString())
                .eventType("REPORT_CREATED")
                .payload(payload)
                .published(false)
                .createdAt(occurredAt)
                .build();

        when(outboxRepository.findTop20ByPublishedFalseOrderByCreatedAtAsc())
                .thenReturn(List.of(outboxEvent));
        when(kafkaTemplate.send(
                eq(OutboxMessageRelayer.REPORTS_CREATED_TOPIC),
                eq(eventId.toString()),
                any(ReportCreatedEvent.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        OutboxMessageRelayer relayer = new OutboxMessageRelayer(
                outboxRepository,
                rabbitTemplate,
                kafkaTemplate,
                new ObjectMapper().findAndRegisterModules()
        );

        relayer.relayPendingEvents();

        verify(kafkaTemplate).send(
                eq(OutboxMessageRelayer.REPORTS_CREATED_TOPIC),
                eq(eventId.toString()),
                argThat(event -> event.eventId().equals(eventId)
                        && event.reportId().equals(reportId)
                        && event.userId().equals(userId)
                        && event.latitude() == -0.1807
                        && event.longitude() == -78.4678
                        && event.severity().equals("HIGH")
                        && event.description().equals("Debris on sidewalk")
                        && event.traceId().equals("trace-123")
                        && event.occurredAt().equals(occurredAt))
        );
        verify(rabbitTemplate).send(
                eq(RabbitMqConfig.REPORTS_EXCHANGE),
                eq(RabbitMqConfig.REPORT_CREATED_ROUTING_KEY),
                argThat((Message message) -> new String(message.getBody(), StandardCharsets.UTF_8)
                        .contains("citizen@example.com"))
        );
        verify(outboxRepository).save(outboxEvent);
        assertNotNull(outboxEvent.getPublishedAt());
    }
}
