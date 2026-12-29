package com.nova.catalog.dto;

import com.nova.catalog.entity.Product;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.Clock;

public record ProductResponse(
        Long id,
        String slug,
        String name,
        String brand,
        String category,
        String description,
        String featureSummary,
        BigDecimal price,
        String currency,
        boolean inStock,
        BigDecimal ratingAverage,
        Integer reviewCount,
        boolean demoRecord,
        String imageTone,
        boolean active,
        String imageUrl,
        String imageAltText,
        String imageSourceType,
        String imageSourceReference,
        boolean imageVerified,
        boolean imageIllustrative,
        boolean imageUsageRightsConfirmed,
        Instant imageUploadedAt,
        String imageStatus) implements java.io.Serializable {

    public static ProductResponse from(Product product) {
        boolean imageAvailable = "ACTIVE".equals(product.getImageStatus())
                && "APPROVED".equals(product.getImageModerationStatus());
        return new ProductResponse(
                product.getId(), product.getSlug(), product.getName(), product.getBrand(),
                product.getCategorySlug(), product.getDescription(), product.getFeatureSummary(),
                product.currentPrice(Instant.now()), product.getCurrency(), product.getStockQuantity() > 0,
                product.getRatingAverage(), product.getReviewCount(), product.isDemoRecord(), product.getImageTone(),
                product.isActive(), imageAvailable ? publicImageUrl(product) : null,
                imageAvailable ? product.getImageAltText() : null,
                imageAvailable ? product.getImageSourceType() : "PLACEHOLDER",
                imageAvailable ? product.getImageSourceReference() : null,
                imageAvailable && product.isImageVerified(), imageAvailable && product.isImageIllustrative(),
                imageAvailable && product.isImageUsageRightsConfirmed(),
                imageAvailable ? product.getImageUploadedAt() : null, product.getImageStatus());
    }

    private static String publicImageUrl(Product product) {
        String key = product.getImagePublicId();
        if (key != null && key.matches("nova/products/[a-f0-9]{64}\\.(png|jpg|webp)")) {
            return "/api/v1/media/public/products/" + product.getId();
        }
        return product.getImageUrl();
    }
}
