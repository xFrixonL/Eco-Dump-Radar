package com.ecodumpradar.report.command.infrastructure.adapter.out.messaging;

import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.entity.OutboxEventEntity;
import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.repository.JpaOutboxEventRepository;
import com.ecodumpradar.report.command.infrastructure.config.RabbitMqConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxMessageRelayer {

    private final JpaOutboxEventRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;

    @Scheduled(fixedDelay = 3000)
    @Transactional
    public void relayPendingEvents() {
        List<OutboxEventEntity> pendingEvents = outboxRepository.findTop20ByPublishedFalseOrderByCreatedAtAsc();

        for (OutboxEventEntity event : pendingEvents) {
            try {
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

                log.info("Outbox event {} relayed to RabbitMQ for report {}", event.getId(), event.getAggregateId());
            } catch (Exception ex) {
                log.error("Failed to relay outbox event {}: {}", event.getId(), ex.getMessage());
            }
        }
    }
}