package com.ecodumpradar.auth.service;

import com.ecodumpradar.auth.dto.AuthResponse;
import com.ecodumpradar.auth.dto.LoginRequest;
import com.ecodumpradar.auth.dto.RegisterRequest;
import com.ecodumpradar.auth.model.UserAccount;
import com.ecodumpradar.auth.model.Role;
import com.ecodumpradar.auth.repository.UserAccountRepository;
import com.ecodumpradar.auth.service.impl.AuthServiceImpl;
import com.ecodumpradar.security.jwt.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserAccountRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RabbitTemplate rabbitTemplate;

    private JwtService jwtService;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService("EcoDumpRadarSuperSecretKeyForJwtSigning2026MustBeLongEnough", 3600000L);
        authService = new AuthServiceImpl(userRepository, passwordEncoder, jwtService, rabbitTemplate);
    }

    @Test
    void registerShouldPersistUserGenerateJwtAndPublishEvent() {
        RegisterRequest req = new RegisterRequest("Frixon Luna", "frixon@test.com", "Password123!", Role.CITIZEN);
        when(userRepository.existsByEmail("frixon@test.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123!")).thenReturn("hashed_secret");
        when(userRepository.save(any(UserAccount.class))).thenAnswer(inv -> {
            UserAccount u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        AuthResponse response = authService.register(req);

        assertEquals("frixon@test.com", response.email());
        assertEquals(Role.CITIZEN, response.role());
        assertTrue(jwtService.isTokenValid(response.accessToken()));
        verify(rabbitTemplate, times(1)).convertAndSend(anyString(), eq("user.registered"), any(Object.class));
    }

    @Test
    void loginShouldThrowIllegalArgumentExceptionWhenPasswordDoesNotMatch() {
        UserAccount existing = UserAccount.builder()
                .id(UUID.randomUUID())
                .email("frixon@test.com")
                .passwordHash("hashed_secret")
                .role(Role.CITIZEN)
                .active(true)
                .build();

        when(userRepository.findByEmail("frixon@test.com")).thenReturn(Optional.of(existing));
        when(passwordEncoder.matches("WrongPass!", "hashed_secret")).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () ->
                authService.login(new LoginRequest("frixon@test.com", "WrongPass!"))
        );
    }
}