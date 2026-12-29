package com.nova.ai.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record AdvisorRequest(
        @NotBlank @Size(max = 500) String query,
        @DecimalMin("0.00") BigDecimal budgetAmount,
        @Size(min = 3, max = 3) String currency,
        @Size(max = 12) List<@Size(max = 60) String> preferences,
        @Min(1) @Max(8) Integer limit) {}
