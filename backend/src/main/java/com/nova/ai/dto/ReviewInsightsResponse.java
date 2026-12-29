package com.nova.ai.dto;

import java.util.List;

public record ReviewInsightsResponse(String summary, int sampleSize, Double ratingAverage,
                                     int positiveReviews, int mixedReviews, int negativeReviews,
                                     List<AspectSummary> aspects, String modelVersion, List<String> limitations) {
    public record AspectSummary(String aspect, int reviewCount, int positiveCount, int negativeCount,
                                List<Long> reviewIds) {}
}
