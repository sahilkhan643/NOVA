package com.nova.ai.dto;

import java.math.BigDecimal;

public record AdvisorCandidate(
        Long id,
        String slug,
        String name,
        String brand,
        String category,
        String description,
        String featureSummary,
        BigDecimal price,
        String currency) {}
