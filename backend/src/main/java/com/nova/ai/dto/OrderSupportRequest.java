package com.nova.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrderSupportRequest(@NotBlank @Size(max = 500) String question) {}
