package com.nova.social.dto;

import java.time.Instant;

public record SocialInviteResponse(Long id, String token, Instant expiresAt) {}
