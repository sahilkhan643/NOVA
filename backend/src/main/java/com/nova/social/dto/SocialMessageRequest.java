package com.nova.social.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SocialMessageRequest(@NotBlank @Size(max = 2000) String message, @Positive Long productId) {}
