package com.nova.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ComparisonVerdictRequest(@NotEmpty @Size(min = 2, max = 4) List<Long> productIds,
                                       @NotBlank @Size(max = 500) String priorities) {}
