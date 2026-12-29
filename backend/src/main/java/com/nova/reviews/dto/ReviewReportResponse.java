package com.nova.reviews.dto;

import com.nova.reviews.entity.ReviewReport;
import java.time.Instant;

public record ReviewReportResponse(Long id, Long reviewId, String productName, String reviewTitle,
                                   String reviewStatus, String reporterName, String reason, String details,
                                   String status, Instant createdAt) {
    public static ReviewReportResponse from(ReviewReport report) {
        String reporter = report.getUser().getDisplayName();
        return new ReviewReportResponse(report.getId(), report.getReview().getId(), report.getReview().getProduct().getName(),
                report.getReview().getTitle(), report.getReview().getStatus(), reporter.isBlank() ? "NOVA customer" : reporter,
                report.getReason(), report.getDetails(), report.getStatus(), report.getCreatedAt());
    }
}
