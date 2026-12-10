package com.ecodumpradar.auth.dto;

import com.ecodumpradar.auth.model.Role;

import java.util.UUID;

public record AuthResponse(
    UUID userId,
    String fullName,
    String email,
    Role role,
    String accessToken
) {}