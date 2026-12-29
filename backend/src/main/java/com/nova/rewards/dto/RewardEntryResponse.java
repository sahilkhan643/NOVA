package com.nova.rewards.dto;

import com.nova.rewards.entity.RewardLedgerEntry;
import java.time.Instant;

public record RewardEntryResponse(Long id, String orderNumber, String eventType, int pointsDelta,
                                  Instant createdAt) {
    public static RewardEntryResponse from(RewardLedgerEntry entry) {
        return new RewardEntryResponse(entry.getId(), entry.getOrder().getOrderNumber(), entry.getEventType(),
                entry.getPointsDelta(), entry.getCreatedAt());
    }
}
