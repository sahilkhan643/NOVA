package com.nova.social.dto;

import java.time.Instant;

public record ComparisonShareCreatedResponse(Long id, String token, Instant expiresAt) {}
