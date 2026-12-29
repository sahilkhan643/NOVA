package com.nova.ai.controller;

import com.nova.ai.dto.ReviewInsightsResponse;
import com.nova.ai.service.ReviewIntelligenceClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/products/{productId}/review-insights")
public class ReviewIntelligenceController {
    private final ReviewIntelligenceClient insights;
    public ReviewIntelligenceController(ReviewIntelligenceClient insights) { this.insights = insights; }

    @GetMapping
    public ReviewInsightsResponse get(@PathVariable Long productId) { return insights.insights(productId); }
}
