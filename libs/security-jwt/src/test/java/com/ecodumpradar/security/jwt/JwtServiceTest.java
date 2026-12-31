package com.ecodumpradar.security.jwt;

import com.ecodumpradar.security.SystemRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.List;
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
                Map.of("email", "citizen@ecodumpradar.com", "roles", List.of("CITIZEN"))
        );

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
        assertEquals(userId, jwtService.extractSubject(token));
        assertEquals("citizen@ecodumpradar.com", jwtService.extractEmail(token));
        assertEquals(java.util.Set.of(SystemRole.CITIZEN), jwtService.extractRoles(token));
    }

    @Test
    void shouldGenerateAndValidateEverySystemRole() {
        for (SystemRole role : SystemRole.values()) {
            String token = jwtService.generateToken(UUID.randomUUID().toString(), List.of(role), Map.of());

            assertTrue(jwtService.isTokenValid(token));
            assertEquals(java.util.Set.of(role), jwtService.extractRoles(token));
            assertTrue(jwtService.hasRole(token, role));
        }
    }

    @Test
    void shouldRejectTamperedOrMalformedToken() {
        assertFalse(jwtService.isTokenValid("invalid.jwt.token"));
    }
}