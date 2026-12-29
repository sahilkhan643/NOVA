package com.nova.social.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ComparisonShareCreateRequest(@NotEmpty @Size(min = 2, max = 4) List<Long> productIds,
                                          @Min(1) @Max(90) int expiresInDays) {}
