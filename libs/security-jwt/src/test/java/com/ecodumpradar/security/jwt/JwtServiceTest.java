package com.ecodumpradar.security.jwt;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        String secret = "EcoDumpRadarSuperSecretKeyForJwtSigning2026MustBeLongEnough";
        jwtService = new JwtService(secret, 3600000L);
    }

    @Test
    void shouldGenerateAndValidateJwtWithClaims() {
        String userId = UUID.randomUUID().toString();
        String token = jwtService.generateToken(
                userId,
                Map.of("email", "citizen@ecodumpradar.com", "role", "CITIZEN")
        );

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
        assertEquals(userId, jwtService.extractSubject(token));
        assertEquals("citizen@ecodumpradar.com", jwtService.extractEmail(token));
    }

    @Test
    void shouldRejectTamperedOrMalformedToken() {
        assertFalse(jwtService.isTokenValid("invalid.jwt.token"));
    }
}