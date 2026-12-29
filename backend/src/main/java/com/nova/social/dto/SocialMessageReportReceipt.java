package com.nova.social.dto;

import com.nova.social.entity.SocialMessageReport;
import java.time.Instant;

public record SocialMessageReportReceipt(Long id, String status, Instant createdAt) {
    public static SocialMessageReportReceipt from(SocialMessageReport report) {
        return new SocialMessageReportReceipt(report.getId(), report.getStatus(), report.getCreatedAt());
    }
}
