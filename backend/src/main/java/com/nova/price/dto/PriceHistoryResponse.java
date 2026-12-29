package com.nova.price.dto;

import com.nova.price.entity.PriceObservation;
import java.math.BigDecimal;
import java.time.Instant;

public record PriceHistoryResponse(Long id, BigDecimal price, String currency, String source, Instant observedAt) {
    public static PriceHistoryResponse from(PriceObservation observation) {
        return new PriceHistoryResponse(observation.getId(), observation.getPrice(), observation.getCurrency(),
                observation.getSource(), observation.getObservedAt());
    }
}
