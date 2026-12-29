package com.nova.catalog.dto;

import com.nova.catalog.entity.Product;
import java.math.BigDecimal;
import java.time.Instant;

public record AdminProductResponse(Long id, String slug, String name, String brand, String category,
                                   String description, String featureSummary, BigDecimal price, String currency,
                                   boolean inStock, int stockQuantity, BigDecimal ratingAverage, Integer reviewCount,
                                   boolean demoRecord, String imageTone, boolean active, String imageUrl,
                                   String imageAltText, String imageSourceType, String imageSourceReference,
                                   boolean imageVerified, boolean imageIllustrative, boolean imageUsageRightsConfirmed,
                                   Long imageUploadedByUserId, Instant imageUploadedAt, String imageStatus,
                                   String imageModerationStatus) {
    public static AdminProductResponse from(Product product) {
        return new AdminProductResponse(product.getId(), product.getSlug(), product.getName(), product.getBrand(),
                product.getCategorySlug(), product.getDescription(), product.getFeatureSummary(), product.getPrice(),
                product.getCurrency(), product.getStockQuantity() > 0, product.getStockQuantity(),
                product.getRatingAverage(), product.getReviewCount(), product.isDemoRecord(), product.getImageTone(),
                product.isActive(), product.getImageUrl(), product.getImageAltText(), product.getImageSourceType(),
                product.getImageSourceReference(), product.isImageVerified(), product.isImageIllustrative(),
                product.isImageUsageRightsConfirmed(), product.getImageUploadedByUserId(), product.getImageUploadedAt(),
                product.getImageStatus(), product.getImageModerationStatus());
    }
}
