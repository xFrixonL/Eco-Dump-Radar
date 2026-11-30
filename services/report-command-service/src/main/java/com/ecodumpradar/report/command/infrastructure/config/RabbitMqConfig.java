package com.ecodumpradar.report.command.infrastructure.config;

import com.ecodumpradar.security.jwt.JwtService;
import org.springframework.amqp.core.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    public static final String REPORTS_EXCHANGE = "edr.reports.exchange";
    public static final String REPORT_CREATED_QUEUE = "edr.report.created.queue";
    public static final String REPORT_CREATED_DLQ = "edr.report.created.dlq";
    public static final String REPORT_CREATED_ROUTING_KEY = "report.created";

    @Bean
    public TopicExchange reportsExchange() {
        return new TopicExchange(REPORTS_EXCHANGE);
    }

    @Bean
    public Queue reportCreatedDlq() {
        return QueueBuilder.durable(REPORT_CREATED_DLQ).build();
    }

    @Bean
    public Queue reportCreatedQueue() {
        return QueueBuilder.durable(REPORT_CREATED_QUEUE)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", REPORT_CREATED_DLQ)
                .build();
    }

    @Bean
    public Binding reportCreatedBinding(Queue reportCreatedQueue, TopicExchange reportsExchange) {
        return BindingBuilder.bind(reportCreatedQueue)
                .to(reportsExchange)
                .with(REPORT_CREATED_ROUTING_KEY);
    }

    @Bean
    public JwtService jwtService(
            @Value("${security.jwt.secret}") String secret,
            @Value("${security.jwt.expiration-ms}") long expirationMs) {
        return new JwtService(secret, expirationMs);
    }
}