package com.nova.beautyimport.dto;

import com.nova.beautyimport.entity.BeautyImportItem;
import java.math.BigDecimal;
import java.time.Instant;

public record BeautyImportItemResponse(Long id, Long batchId, String slug, String name, String brand,
                                       String categorySlug, String description, String featureSummary,
                                       String externalProductUrl, String externalImageUrl,
                                       BigDecimal proposedPrice, String proposedCurrency,
                                       Integer proposedStockQuantity, BigDecimal verifiedPrice,
                                       String verifiedCurrency, Integer verifiedStockQuantity,
                                       String priceSourceReference, String stockSourceReference,
                                       String status, Long importedProductId, Instant reviewedAt) {
    public static BeautyImportItemResponse from(BeautyImportItem item) {
        return new BeautyImportItemResponse(item.getId(), item.getBatchId(), item.getSlug(), item.getName(),
                item.getBrand(), item.getCategorySlug(), item.getDescription(), item.getFeatureSummary(),
                item.getExternalProductUrl(), item.getExternalImageUrl(), item.getProposedPrice(),
                item.getProposedCurrency(), item.getProposedStockQuantity(), item.getVerifiedPrice(),
                item.getVerifiedCurrency(), item.getVerifiedStockQuantity(), item.getPriceSourceReference(),
                item.getStockSourceReference(), item.getStatus(), item.getImportedProductId(), item.getReviewedAt());
    }
}
