package com.nova.catalog;

import com.nova.catalog.dto.ProductResponse;
import com.nova.catalog.entity.Product;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class ProductImageVisibilityTest {
    private Product productWithPendingImage() {
        Product product = new Product("audit-item", "Audit item", "Test brand", "test-category",
                "Test description", null, BigDecimal.TEN, "INR", 1, "green");
        product.setProductImage("https://media.example.test/item.png", "test-key", "Test image",
                "SELLER_PROVIDED", "Test fixture", true, false, true, 1L);
        return product;
    }

    @Test
    void pendingImageIsNotExposedToStorefront() {
        ProductResponse response = ProductResponse.from(productWithPendingImage());
        assertNull(response.imageUrl());
        assertEquals("PLACEHOLDER", response.imageSourceType());
        assertFalse(response.imageVerified());
    }

    @Test
    void approvalAloneDoesNotPublishAndHidingRemovesPublicUrl() {
        Product product = productWithPendingImage();
        product.setImageModerationStatus("APPROVED");
        assertNull(ProductResponse.from(product).imageUrl());
        product.setImageStatus("ACTIVE");
        assertEquals("https://media.example.test/item.png", ProductResponse.from(product).imageUrl());
        product.setImageStatus("HIDDEN");
        assertNull(ProductResponse.from(product).imageUrl());
    }

    @Test
    void replacementAndDeletionRemovePreviousPublicVisibility() {
        Product product = productWithPendingImage();
        product.setImageModerationStatus("APPROVED");
        product.setImageStatus("ACTIVE");
        product.setProductImage("https://media.example.test/new.png", "new-key", "New image",
                "SELLER_PROVIDED", "Test fixture", true, false, true, 1L);
        assertNull(ProductResponse.from(product).imageUrl());
        product.clearProductImage();
        assertNull(ProductResponse.from(product).imageUrl());
        assertEquals("NO_IMAGE", ProductResponse.from(product).imageStatus());
    }
}
