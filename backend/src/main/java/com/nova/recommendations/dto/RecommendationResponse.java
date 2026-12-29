package com.nova.recommendations.dto;

import com.nova.catalog.dto.ProductResponse;
import java.util.List;

public record RecommendationResponse(List<ProductResponse> products, boolean personalized,
                                     List<String> interestCategories, String reason) {}
