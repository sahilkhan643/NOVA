package com.nova.ai.dto;

import java.math.BigDecimal;
import java.util.List;

public record BudgetAdvisorRequest(BigDecimal availableAmount, String currency, String priorities,
                                   int limit, List<AdvisorCandidate> candidates) {}
