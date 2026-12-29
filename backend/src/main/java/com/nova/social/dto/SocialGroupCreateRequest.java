package com.nova.social.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SocialGroupCreateRequest(@NotBlank @Size(max = 100) String name) {}
