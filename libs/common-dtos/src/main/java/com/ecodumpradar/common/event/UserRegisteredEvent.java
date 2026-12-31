package com.ecodumpradar.common.event;

import java.time.Instant;
import java.util.UUID;

public record UserRegisteredEvent(
        UUID userId,
        String fullName,
        String email,
        String role,
        String traceId,
        Instant occurredAt
) {}
