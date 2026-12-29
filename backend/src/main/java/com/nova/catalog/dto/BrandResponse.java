package com.nova.catalog.dto;

import com.nova.catalog.entity.Brand;

public record BrandResponse(Long id, String slug, String name, String websiteUrl, boolean active, String imageUrl)
        implements java.io.Serializable {
    public static BrandResponse from(Brand brand, String imageUrl) {
        return new BrandResponse(brand.getId(), brand.getSlug(), brand.getName(), brand.getWebsiteUrl(), brand.isActive(), imageUrl);
    }
}
