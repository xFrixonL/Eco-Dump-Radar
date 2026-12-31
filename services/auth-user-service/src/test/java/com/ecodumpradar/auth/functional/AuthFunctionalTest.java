package com.ecodumpradar.auth.functional;

import com.ecodumpradar.security.jwt.JwtService;
import com.ecodumpradar.security.SystemRole;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:auth_func_db;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "eureka.client.enabled=false"
})
class AuthFunctionalTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @Test
    void registerAndLoginFlowShouldReturnCreatedAndJwt() throws Exception {
        String registerJson = """
                {
                  "fullName": "Functional User",
                  "email": "func@ecodumpradar.com",
                  "password": "Password123!",
                  "role": "CITIZEN"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());

        String loginJson = """
                {
                  "email": "func@ecodumpradar.com",
                  "password": "Password123!"
                }
                """;

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("func@ecodumpradar.com"));
    }

    @Test
    void elevatedRolesRequireSuperAdminAuthorization() throws Exception {
        String elevatedRegistration = """
                {
                  "fullName": "Municipal Admin",
                  "email": "municipal-admin@ecodumpradar.com",
                  "password": "Password123!",
                  "role": "MUNICIPAL_ADMIN"
                }
                """;
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(elevatedRegistration))
                .andExpect(status().isForbidden());

        String token = jwtService.generateToken(
                UUID.randomUUID().toString(),
                List.of(SystemRole.SUPER_ADMIN),
                Map.of("email", "superadmin@ecodumpradar.com")
        );
        mockMvc.perform(post("/api/v1/auth/register")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(elevatedRegistration))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("MUNICIPAL_ADMIN"));
    }
}