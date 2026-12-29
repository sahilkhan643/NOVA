package com.nova.social.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record SocialInviteRequest(@Min(1) @Max(30) int expiresInDays) {}
