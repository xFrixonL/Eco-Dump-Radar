package com.ecodumpradar.report.command.infrastructure.adapter.out.messaging;

import com.ecodumpradar.common.event.ReportCreatedEvent;
import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.entity.OutboxEventEntity;
import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.repository.JpaOutboxEventRepository;
import com.ecodumpradar.report.command.infrastructure.config.RabbitMqConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxMessageRelayer {

    static final String REPORTS_CREATED_TOPIC = "edr.reports.created";

    private final JpaOutboxEventRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    private final KafkaTemplate<String, ReportCreatedEvent> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelay = 3000)
    @Transactional
    public void relayPendingEvents() {
        List<OutboxEventEntity> pendingEvents = outboxRepository.findTop20ByPublishedFalseOrderByCreatedAtAsc();

        for (OutboxEventEntity event : pendingEvents) {
            try {
                ReportCreatedEvent reportCreatedEvent = toReportCreatedEvent(event);

                kafkaTemplate.send(
                        REPORTS_CREATED_TOPIC,
                        reportCreatedEvent.eventId().toString(),
                        reportCreatedEvent
                ).get();

                Message message = MessageBuilder
                        .withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .build();

                rabbitTemplate.send(
                        RabbitMqConfig.REPORTS_EXCHANGE,
                        RabbitMqConfig.REPORT_CREATED_ROUTING_KEY,
                        message
                );

                event.setPublished(true);
                event.setPublishedAt(Instant.now());
                outboxRepository.save(event);

                log.info("Outbox event {} relayed to Kafka and RabbitMQ for report {}", event.getId(), event.getAggregateId());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                log.error("Interrupted while relaying outbox event {}: {}", event.getId(), ex.getMessage());
            } catch (ExecutionException ex) {
                log.error("Failed to publish outbox event {} to Kafka: {}", event.getId(), ex.getMessage());
            } catch (IOException | RuntimeException ex) {
                log.error("Failed to relay outbox event {}: {}", event.getId(), ex.getMessage());
            }
        }
    }

    private ReportCreatedEvent toReportCreatedEvent(OutboxEventEntity event) throws IOException {
        JsonNode payload = objectMapper.readTree(event.getPayload());
        UUID eventId = UUID.fromString(payload.path("eventId").asText(event.getId().toString()));
        String userId = payload.path("userId").asText(payload.path("reporterId").asText());

        return new ReportCreatedEvent(
                eventId,
                UUID.fromString(payload.path("reportId").asText()),
                UUID.fromString(userId),
                payload.path("latitude").asDouble(),
                payload.path("longitude").asDouble(),
                payload.path("severity").asText(),
                payload.path("description").asText(),
                payload.path("traceId").asText(""),
                Instant.parse(payload.path("occurredAt").asText())
        );
    }
}