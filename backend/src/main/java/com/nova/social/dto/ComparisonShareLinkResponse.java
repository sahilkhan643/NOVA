package com.nova.social.dto;

import com.nova.social.entity.ComparisonShareLink;
import java.time.Instant;

public record ComparisonShareLinkResponse(Long id, Instant createdAt, Instant expiresAt) {
    public static ComparisonShareLinkResponse from(ComparisonShareLink link) {
        return new ComparisonShareLinkResponse(link.getId(), link.getCreatedAt(), link.getExpiresAt());
    }
}
