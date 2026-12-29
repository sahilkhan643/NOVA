package com.nova.social.dto;

import com.nova.catalog.dto.ProductResponse;
import com.nova.social.entity.SharedProduct;
import java.time.Instant;

public record SharedProductResponse(Long id, ProductResponse product, Long sharedByUserId,
                                    String sharedByName, String note, Instant createdAt) {
    public static SharedProductResponse from(SharedProduct shared) {
        return new SharedProductResponse(shared.getId(), ProductResponse.from(shared.getProduct()),
                shared.getSharedBy().getId(), shared.getSharedBy().getDisplayName(), shared.getNote(), shared.getCreatedAt());
    }
}
