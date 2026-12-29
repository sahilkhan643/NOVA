package com.nova.beautyimport.dto;

import com.nova.beautyimport.entity.BeautyImportBatch;
import java.time.Instant;

public record BeautyImportBatchResponse(Long id, String sourceReference, String status,
                                        Long createdBy, Instant createdAt, Instant completedAt,
                                        long pendingItems, long importedItems, long rejectedItems) {
    public static BeautyImportBatchResponse from(BeautyImportBatch batch, long pending, long imported, long rejected) {
        return new BeautyImportBatchResponse(batch.getId(), batch.getSourceReference(), batch.getStatus(),
                batch.getCreatedBy(), batch.getCreatedAt(), batch.getCompletedAt(), pending, imported, rejected);
    }
}
