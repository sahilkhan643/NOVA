package com.nova.social.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SharedProductRequest(@NotNull @Positive Long productId, @Size(max = 1000) String note) {}
