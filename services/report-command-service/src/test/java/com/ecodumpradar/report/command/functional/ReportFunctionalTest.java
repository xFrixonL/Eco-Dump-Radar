package com.ecodumpradar.report.command.functional;

import com.ecodumpradar.common.event.ReportCreatedEvent;
import com.ecodumpradar.report.command.infrastructure.adapter.out.persistence.repository.JpaOutboxEventRepository;
import com.ecodumpradar.security.jwt.JwtService;
import com.ecodumpradar.security.SystemRole;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:report_func_db;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "eureka.client.enabled=false",
        "spring.task.scheduling.enabled=false"
})
class ReportFunctionalTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JpaOutboxEventRepository outboxRepository;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @MockitoBean
    private KafkaTemplate<String, ReportCreatedEvent> kafkaTemplate;

    @Test
    void shouldRejectUnauthorizedRequestAndPersistReportWithOutboxWhenAuthorized() throws Exception {
        String payload = """
                {
                  "latitude": -0.1807,
                  "longitude": -78.4678,
                  "addressReference": "La Carolina, Quito",
                  "description": "Construction debris blocking sidewalk",
                  "severity": "HIGH"
                }
                """;

        // 1. Without a token, the request must return 401 Unauthorized.
        mockMvc.perform(post("/api/v1/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isUnauthorized());

        // 2. With a valid JWT, create the report and persist its outbox event.
        String token = jwtService.generateToken(
                UUID.randomUUID().toString(),
                java.util.List.of(SystemRole.FIELD_OPERATOR),
                Map.of("email", "inspector@ecodumpradar.com")
        );

        mockMvc.perform(post("/api/v1/reports")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.severity").value("HIGH"));

        assertEquals(1, outboxRepository.count());

        // 3. GET /api/v1/reports must return the created report.
        mockMvc.perform(get("/api/v1/reports")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].addressReference").value("La Carolina, Quito"));
    }
}