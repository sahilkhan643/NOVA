package com.nova.recommendations.controller;

import com.nova.recommendations.dto.RecommendationResponse;
import com.nova.recommendations.service.RecommendationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/recommendations")
public class RecommendationController {
    private final RecommendationService recommendations;

    public RecommendationController(RecommendationService recommendations) { this.recommendations = recommendations; }

    @GetMapping("/for-you")
    public RecommendationResponse forCustomer(@AuthenticationPrincipal Jwt jwt) {
        return recommendations.forCustomer(Long.parseLong(jwt.getSubject()));
    }
}
