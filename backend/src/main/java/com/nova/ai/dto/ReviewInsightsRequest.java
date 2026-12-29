package com.nova.ai.dto;

import java.util.List;

public record ReviewInsightsRequest(String productName, List<ApprovedReview> reviews) {
    public record ApprovedReview(Long id, int rating, String title, String body) {}
}
