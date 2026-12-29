package com.nova.ai.dto;

import java.util.List;

public record AdvisorResponse(String summary, String modelVersion, List<Recommendation> recommendations, List<String> limitations) {
    public record Recommendation(
            Long productId,
            String slug,
            int rank,
            String reason,
            List<String> pros,
            List<String> cons,
            List<String> evidence,
            String confidence) {}
}
