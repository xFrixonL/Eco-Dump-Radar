package com.ecodumpradar.security.jwt;

import com.ecodumpradar.security.SystemRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public class JwtService {

    private final SecretKey secretKey;
    private final long expirationMs;

    public JwtService(String secret, long expirationMs) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    public String generateToken(String subject, Map<String, Object> extraClaims) {
        Map<String, Object> claims = new HashMap<>(extraClaims);
        Object rawRoles = claims.remove("roles");
        Object legacyRole = claims.remove("role");
        Collection<?> roles = rawRoles instanceof Collection<?> collection
                ? collection
                : legacyRole == null ? List.of() : List.of(legacyRole);
        List<String> normalizedRoles = normalizeRoles(roles).stream().map(Enum::name).toList();
        if (normalizedRoles.isEmpty()) {
            throw new IllegalArgumentException("At least one system role is required");
        }
        claims.put("roles", normalizedRoles);

        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationMs))
                .signWith(secretKey)
                .compact();
    }

    public String generateToken(String subject, Collection<SystemRole> roles, Map<String, Object> extraClaims) {
        Map<String, Object> claims = new HashMap<>(extraClaims);
        claims.put("roles", roles);
        return generateToken(subject, claims);
    }

    public String extractSubject(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public String extractRole(String token) {
        return extractRoles(token).stream().findFirst().map(Enum::name).orElse(null);
    }

    public Set<SystemRole> extractRoles(String token) {
        return extractClaim(token, claims -> {
            Object value = claims.get("roles");
            if (!(value instanceof Collection<?> roles)) {
                throw new IllegalArgumentException("Token roles claim is missing or invalid");
            }
            return Collections.unmodifiableSet(new LinkedHashSet<>(normalizeRoles(roles)));
        });
    }

    public boolean hasRole(String token, SystemRole role) {
        return extractRoles(token).contains(role);
    }

    public String extractTokenFromAuthorizationHeader(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new IllegalArgumentException("A Bearer token is required");
        }
        String token = authorizationHeader.substring(7).trim();
        if (token.isEmpty()) {
            throw new IllegalArgumentException("A Bearer token is required");
        }
        return token;
    }

    public boolean isTokenValid(String token) {
        try {
            Claims claims = parseClaims(token);
            Date expiration = claims.getExpiration();
            return expiration != null
                    && expiration.after(new Date())
                    && claims.get("roles") instanceof Collection<?> roles
                    && !normalizeRoles(roles).isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        return claimsResolver.apply(parseClaims(token));
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private List<SystemRole> normalizeRoles(Collection<?> values) {
        LinkedHashSet<SystemRole> normalized = new LinkedHashSet<>();
        for (Object value : values) {
            if (value instanceof SystemRole role) {
                normalized.add(role);
            } else if (value instanceof String roleName) {
                try {
                    normalized.add(SystemRole.valueOf(roleName));
                } catch (IllegalArgumentException exception) {
                    throw new IllegalArgumentException("Token contains an unsupported system role", exception);
                }
            } else {
                throw new IllegalArgumentException("Token contains an invalid system role");
            }
        }
        return new ArrayList<>(normalized);
    }

    public String extractEmail(String token) {
        return extractClaim(token, claims -> claims.get("email", String.class));
    }
}