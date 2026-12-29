package com.nova.auth.dto;

import java.time.Instant;

public record AuthResponse(String accessToken, String tokenType, long expiresIn, Instant accessTokenExpiresAt,
                           String refreshToken, long refreshExpiresIn, UserResponse user) {}
