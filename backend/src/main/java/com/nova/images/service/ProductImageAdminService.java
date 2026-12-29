package com.nova.images.service;

import com.nova.catalog.dto.AdminProductResponse;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.util.Locale;
import java.util.Set;

@Service
public class ProductImageAdminService {
    private static final Logger log = LoggerFactory.getLogger(ProductImageAdminService.class);
    private final ProductRepository products;
    private final ProductImageStorage storage;

    public ProductImageAdminService(ProductRepository products, ProductImageStorage storage) {
        this.products = products;
        this.storage = storage;
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product"}, allEntries = true)
    public AdminProductResponse upload(Long productId, MultipartFile file, String altText, String requestedSourceType,
                                       String sourceReference, boolean rightsConfirmed, Long uploaderId) {
        if (altText == null || altText.isBlank() || altText.strip().length() > 180) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image alt text must be 1 to 180 characters");
        }
        String sourceType = requestedSourceType == null ? "" : requestedSourceType.strip().toUpperCase(Locale.ROOT);
        Set<String> supported = Set.of("VERIFIED_PRODUCT", "SELLER_PROVIDED", "LICENSED_ILLUSTRATIVE", "AI_ILLUSTRATIVE", "UNVERIFIED");
        if (!supported.contains(sourceType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a supported image source type");
        }
        if (sourceReference == null || sourceReference.isBlank() || sourceReference.strip().length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image source or provenance details must be 1 to 500 characters");
        }
        if (!rightsConfirmed) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confirm that you have rights to publish this image");
        }
        Product product = products.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        String previousPublicId = product.getImagePublicId();
        ProductImageStorage.UploadedImage image = storage.upload(file, productId);
        boolean verified = sourceType.equals("VERIFIED_PRODUCT") || sourceType.equals("SELLER_PROVIDED");
        boolean illustrative = sourceType.equals("LICENSED_ILLUSTRATIVE") || sourceType.equals("AI_ILLUSTRATIVE");
        product.setProductImage(image.secureUrl(), image.publicId(), altText.strip(), sourceType,
                sourceReference.strip(), verified, illustrative, true, uploaderId);
        scheduleDeleteIfOrphaned(previousPublicId, image.publicId());
        return AdminProductResponse.from(product);
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product"}, allEntries = true)
    public AdminProductResponse setVisibility(Long productId, boolean visible) {
        Product product = products.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (visible && (product.getImageUrl() == null || product.getImageUrl().isBlank())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Upload an image before showing it");
        }
        if (visible && !"APPROVED".equals(product.getImageModerationStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Approve this image before showing it publicly");
        }
        product.setImageStatus(visible ? "ACTIVE" : "HIDDEN");
        return AdminProductResponse.from(product);
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product"}, allEntries = true)
    public AdminProductResponse moderate(Long productId, String decision) {
        Product product = products.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        String normalized = decision == null ? "" : decision.strip().toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVED", "REJECTED").contains(normalized)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose APPROVED or REJECTED");
        }
        if (product.getImageUrl() == null || product.getImageUrl().isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Upload an image before reviewing it");
        }
        if (!product.isImageUsageRightsConfirmed()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Image usage rights must be attested before review");
        }
        product.setImageModerationStatus(normalized);
        return AdminProductResponse.from(product);
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product"}, allEntries = true)
    public AdminProductResponse deleteImage(Long productId) {
        if (!storage.supportsDelete()) {
            throw new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED,
                    "Managed image deletion is available only with the R2 storage provider");
        }
        Product product = products.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (product.getImagePublicId() == null || product.getImagePublicId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This product has no managed image to delete");
        }
        if (!"HIDDEN".equals(product.getImageStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hide the product image before deleting it");
        }
        String objectKey = product.getImagePublicId();
        if (!isR2ProductKey(objectKey)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This image is not stored in the active R2 product-image namespace");
        }
        product.clearProductImage();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    if (!products.existsByImagePublicId(objectKey)) storage.delete(objectKey);
                } catch (RuntimeException error) {
                    log.warn("R2 image cleanup failed after database metadata was cleared; object key retained for cleanup");
                }
            }
        });
        return AdminProductResponse.from(product);
    }

    private void scheduleDeleteIfOrphaned(String previousPublicId, String currentPublicId) {
        if (!storage.supportsDelete() || !isR2ProductKey(previousPublicId)
                || previousPublicId.equals(currentPublicId)) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    if (!products.existsByImagePublicId(previousPublicId)) storage.delete(previousPublicId);
                } catch (RuntimeException error) {
                    log.warn("Old R2 image cleanup failed after replacement; object key retained for cleanup");
                }
            }
        });
    }

    private boolean isR2ProductKey(String value) {
        return value != null && value.matches("nova/products/[a-f0-9]{64}\\.(png|jpg|webp)");
    }
}
