package com.nova.images.dto;

import com.nova.images.entity.MediaAsset;
import java.time.Instant;

public record MediaAssetResponse(Long id, String assetType, String ownerKey, String url,
                                 String altText, String title, String targetUrl,
                                 String sourceType, String sourceReference,
                                 String moderationStatus, Instant createdAt)
        implements java.io.Serializable {
    public static MediaAssetResponse from(MediaAsset asset) {
        return new MediaAssetResponse(asset.getId(), asset.getAssetType(), asset.getOwnerKey(),
                asset.getPublicUrl(), asset.getAltText(), asset.getTitle(), asset.getTargetUrl(),
                asset.getSourceType(), asset.getSourceReference(), asset.getModerationStatus(), asset.getCreatedAt());
    }
}
