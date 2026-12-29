package com.nova.social.dto;

import com.nova.social.entity.SocialMessageReport;
import java.time.Instant;

public record SocialMessageReportAdminResponse(Long id, Long groupId, String groupName, Long messageId,
                                               String senderName, String message, String reporterName,
                                               String reason, String details, Instant createdAt) {
    public static SocialMessageReportAdminResponse from(SocialMessageReport report) {
        String reporter = report.getReporter().getDisplayName();
        String sender = report.getMessage().getSender().getDisplayName();
        return new SocialMessageReportAdminResponse(report.getId(), report.getGroup().getId(),
                report.getGroup().getName(), report.getMessage().getId(), sender, report.getMessage().getMessage(),
                reporter.isBlank() ? "NOVA customer" : reporter, report.getReason(), report.getDetails(), report.getCreatedAt());
    }
}
