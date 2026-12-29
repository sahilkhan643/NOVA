package com.nova.budget.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record BudgetItemRequest(@NotNull @Positive Long productId, @Min(1) @Max(50) int quantity) {}
