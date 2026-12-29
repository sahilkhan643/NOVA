package com.nova.social.dto;

import jakarta.validation.constraints.NotNull;

public record SocialNotificationPreferenceRequest(@NotNull Boolean enabled) {}
