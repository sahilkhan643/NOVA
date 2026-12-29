package com.nova.ai.dto;

import java.util.List;

public record BudgetAdvisorResponse(String summary, String modelVersion, List<Option> options,
                                    List<String> limitations) {
    public record Option(Long productId, String reason) {}
}
