package com.ecodumpradar.auth.dto;

import com.ecodumpradar.security.SystemRole;

import java.util.UUID;

public record AuthResponse(
    UUID userId,
    String fullName,
    String email,
    SystemRole role,
    String accessToken
) {}