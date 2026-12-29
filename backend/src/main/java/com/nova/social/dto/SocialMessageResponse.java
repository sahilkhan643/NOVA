package com.nova.social.dto;

import com.nova.catalog.dto.ProductResponse;
import com.nova.social.entity.SocialGroupMessage;
import java.time.Instant;

public record SocialMessageResponse(Long id, Long senderUserId, String senderName, String message,
                                    ProductResponse product, Instant createdAt) {
    public static SocialMessageResponse from(SocialGroupMessage message) {
        return new SocialMessageResponse(message.getId(), message.getSender().getId(), message.getSender().getDisplayName(),
                message.getMessage(), message.getProduct() == null ? null : ProductResponse.from(message.getProduct()), message.getCreatedAt());
    }
}
