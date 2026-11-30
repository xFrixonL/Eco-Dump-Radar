package com.ecodumpradar.auth.service.impl;

import com.ecodumpradar.auth.config.RabbitMqConfig;
import com.ecodumpradar.auth.dto.AuthResponse;
import com.ecodumpradar.auth.dto.LoginRequest;
import com.ecodumpradar.auth.dto.RegisterRequest;
import com.ecodumpradar.auth.model.Role;
import com.ecodumpradar.auth.model.UserAccount;
import com.ecodumpradar.auth.repository.UserAccountRepository;
import com.ecodumpradar.auth.service.AuthService;
import com.ecodumpradar.security.jwt.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserAccountRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RabbitTemplate rabbitTemplate;

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new IllegalArgumentException("Email is already registered: " + request.email());
        }

        Role assignedRole = request.role() != null ? request.role() : Role.CITIZEN;

        UserAccount user = UserAccount.builder()
                .fullName(request.fullName())
                .email(request.email().toLowerCase().trim())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(assignedRole)
                .build();

        UserAccount savedUser = userRepository.save(user);

        String token = buildUserToken(savedUser);

        Map<String, Object> eventPayload = Map.of(
                "eventType", "USER_REGISTERED",
                "userId", savedUser.getId().toString(),
                "fullName", savedUser.getFullName(),
                "email", savedUser.getEmail(),
                "role", savedUser.getRole().name(),
                "occurredAt", Instant.now().toString()
        );

        rabbitTemplate.convertAndSend(
                RabbitMqConfig.AUTH_EXCHANGE,
                RabbitMqConfig.USER_REGISTERED_ROUTING_KEY,
                eventPayload
        );
        log.info("Published USER_REGISTERED event to RabbitMQ for user {}", savedUser.getEmail());

        return new AuthResponse(
                savedUser.getId(),
                savedUser.getFullName(),
                savedUser.getEmail(),
                savedUser.getRole(),
                token
        );
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        UserAccount user = userRepository.findByEmail(request.email().toLowerCase().trim())
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));

        if (!user.isActive() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid email or password");
        }

        String token = buildUserToken(user);

        return new AuthResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                token
        );
    }

    @Override
    public boolean validateToken(String token) {
        return jwtService.isTokenValid(token);
    }

    private String buildUserToken(UserAccount user) {
        return jwtService.generateToken(
                user.getId().toString(),
                Map.of(
                        "email", user.getEmail(),
                        "role", user.getRole().name(),
                        "fullName", user.getFullName()
                )
        );
    }
}