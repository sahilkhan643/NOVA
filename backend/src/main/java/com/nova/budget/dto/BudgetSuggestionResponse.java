package com.nova.budget.dto;

import com.nova.catalog.dto.ProductResponse;
import java.math.BigDecimal;
import java.util.List;

public record BudgetSuggestionResponse(BigDecimal availableAmount, String currency, String summary,
                                       String modelVersion, List<Option> options, List<String> limitations) {
    public record Option(ProductResponse product, BigDecimal unitPrice, String reason, String evidence) {}
}
