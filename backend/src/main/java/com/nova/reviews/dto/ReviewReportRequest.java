package com.nova.reviews.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReviewReportRequest(
        @NotBlank @Size(max = 48) String reason,
        @Size(max = 1000) String details) {}
