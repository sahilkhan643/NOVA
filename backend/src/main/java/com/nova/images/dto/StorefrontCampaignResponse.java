package com.nova.images.dto;

import com.nova.images.entity.MediaAsset;

public record StorefrontCampaignResponse(Long id, String placement, String imageUrl,
                                         String altText, String title, String targetUrl, int sortOrder)
        implements java.io.Serializable {
    public static StorefrontCampaignResponse from(MediaAsset asset) {
        return new StorefrontCampaignResponse(asset.getId(), asset.getOwnerKey(), asset.getPublicUrl(),
                asset.getAltText(), asset.getTitle(), asset.getTargetUrl(), asset.getSortOrder());
    }
}
