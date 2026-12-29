package com.nova.price.dto;

import com.nova.catalog.dto.ProductResponse;
import com.nova.price.entity.PriceAlert;
import java.math.BigDecimal;
import java.time.Instant;

public record PriceAlertResponse(Long id, ProductResponse product, BigDecimal targetPrice, String currency,
                                 boolean active, Instant triggeredAt, Instant createdAt) {
    public static PriceAlertResponse from(PriceAlert alert) {
        return new PriceAlertResponse(alert.getId(), ProductResponse.from(alert.getProduct()), alert.getTargetPrice(),
                alert.getCurrency(), alert.isActive(), alert.getTriggeredAt(), alert.getCreatedAt());
    }
}
