package com.nova.images.service;

import com.nova.auth.repository.UserAccountRepository;
import com.nova.catalog.repository.BrandRepository;
import com.nova.catalog.repository.CategoryRepository;
import com.nova.catalog.repository.ProductRepository;
import com.nova.images.dto.MediaAssetResponse;
import com.nova.images.dto.PrivateDocumentDownloadResponse;
import com.nova.images.dto.PrivateDocumentResponse;
import com.nova.images.dto.StorefrontCampaignResponse;
import com.nova.images.entity.MediaAsset;
import com.nova.images.repository.MediaAssetRepository;
import com.nova.reviews.entity.Review;
import com.nova.reviews.repository.ReviewRepository;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MediaAssetService {
    private static final Logger log = LoggerFactory.getLogger(MediaAssetService.class);
    private static final List<String> PUBLIC_TYPES = List.of(
            "CATEGORY_IMAGE", "BRAND_LOGO", "BEAUTY_BANNER", "HOMEPAGE_PROMOTION");

    private final ObjectProvider<MediaObjectStorage> storageProvider;
    private final MediaAssetRepository assets;
    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final ReviewRepository reviews;
    private final UserAccountRepository users;
    private final ProductRepository products;

    public MediaAssetService(ObjectProvider<MediaObjectStorage> storageProvider,
                             MediaAssetRepository assets,
                             CategoryRepository categories,
                             BrandRepository brands,
                             ReviewRepository reviews,
                             UserAccountRepository users,
                             ProductRepository products) {
        this.storageProvider = storageProvider;
        this.assets = assets;
        this.categories = categories;
        this.brands = brands;
        this.reviews = reviews;
        this.users = users;
        this.products = products;
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-categories", "catalog-brands", "storefront-homepage", "beauty-page", "admin-dashboard"}, allEntries = true)
    public MediaAssetResponse uploadPublic(String requestedType, String requestedOwnerKey, MultipartFile file,
                                           String altText, String title, String targetUrl,
                                           String sourceType, String sourceReference,
                                           boolean rightsConfirmed, int sortOrder, long adminId) {
        String type = normalize(requestedType);
        if (!PUBLIC_TYPES.contains(type)) throw badRequest("This public media type is not supported");
        String ownerKey = validateOwner(type, requestedOwnerKey);
        requireAltAndRights(altText, sourceType, sourceReference, rightsConfirmed);
        if (title != null && title.strip().length() > 180) throw badRequest("Media title must be at most 180 characters");
        String safeTargetUrl = safeTargetUrl(targetUrl);
        MediaObjectStorage storage = storage();
        MediaObjectStorage.StoredObject object = storage.storePublicImage(file, namespace(type));
        cleanupOnRollback(storage, object.objectKey());
        MediaAsset asset = new MediaAsset(type, ownerKey, null, object,
                altText.strip(), cleanOptional(title), safeTargetUrl,
                normalizeSourceType(sourceType), sourceReference.strip(), true, "PENDING", sortOrder, adminId);
        asset = assets.save(asset);
        return MediaAssetResponse.from(asset);
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "admin-dashboard"}, allEntries = true)
    public MediaAssetResponse uploadReviewImage(long userId, long productId, long reviewId, MultipartFile file,
                                                String altText, String sourceReference, boolean rightsConfirmed) {
        Review review = reviews.findByIdAndUser_IdAndProduct_Id(reviewId, userId, productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
        if (!List.of("PENDING", "APPROVED").contains(review.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Images can only be added to a pending or approved review");
        }
        String ownerKey = Long.toString(reviewId);
        if (assets.countByAssetTypeAndOwnerKeyAndOwnerUserId("REVIEW_IMAGE", ownerKey, userId) >= 5) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A review can have up to five images");
        }
        requireAltAndRights(altText, "CUSTOMER_UPLOAD", sourceReference, rightsConfirmed);
        MediaObjectStorage storage = storage();
        MediaObjectStorage.StoredObject object = storage.storePublicImage(file, "review-images");
        cleanupOnRollback(storage, object.objectKey());
        MediaAsset asset = new MediaAsset("REVIEW_IMAGE", ownerKey, userId, object, altText.strip(),
                null, null, "CUSTOMER_UPLOAD", sourceReference.strip(), true, "PENDING", 0, userId);
        return MediaAssetResponse.from(assets.save(asset));
    }

    @Transactional
    public PrivateDocumentResponse uploadPrivateDocument(long userId, MultipartFile file, String title) {
        if (title == null || title.isBlank() || title.strip().length() > 180) {
            throw badRequest("Document title must be 1 to 180 characters");
        }
        if (!users.existsById(userId)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable");
        MediaObjectStorage storage = storage();
        MediaObjectStorage.StoredObject object = storage.storePrivateDocument(file, userId);
        cleanupOnRollback(storage, object.objectKey());
        MediaAsset asset = new MediaAsset("PRIVATE_DOCUMENT", Long.toString(userId), userId, object,
                null, title.strip(), null, null, null, false, "ACTIVE", 0, userId);
        return PrivateDocumentResponse.from(assets.save(asset));
    }

    @Transactional(readOnly = true)
    public List<PrivateDocumentResponse> privateDocuments(long userId) {
        return assets.findAllByAssetTypeAndOwnerUserIdOrderByCreatedAtDesc("PRIVATE_DOCUMENT", userId)
                .stream().map(PrivateDocumentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public PrivateDocumentDownloadResponse privateDocumentDownload(long userId, long documentId) {
        MediaAsset asset = assets.findByIdAndAssetTypeAndOwnerUserId(documentId, "PRIVATE_DOCUMENT", userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        Instant expiresAt = Instant.now().plus(Duration.ofMinutes(3));
        return new PrivateDocumentDownloadResponse(storage().privateDownloadUrl(asset.getObjectKey(), Duration.ofMinutes(3)), expiresAt);
    }

    @Transactional
    public void deletePrivateDocument(long userId, long documentId) {
        MediaAsset asset = assets.findByIdAndAssetTypeAndOwnerUserId(documentId, "PRIVATE_DOCUMENT", userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        String key = asset.getObjectKey();
        assets.delete(asset);
        scheduleDeleteIfOrphaned(key, asset.getId());
    }

    @Transactional(readOnly = true)
    public List<MediaAssetResponse> pendingAssets() {
        return assets.findAllByModerationStatusOrderByCreatedAtAsc("PENDING")
                .stream().map(MediaAssetResponse::from).toList();
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-categories", "catalog-brands", "catalog-products", "catalog-product",
            "storefront-homepage", "beauty-page", "admin-dashboard"}, allEntries = true)
    public MediaAssetResponse moderate(long assetId, String requestedStatus) {
        MediaAsset asset = assets.findById(assetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Media asset not found"));
        if (asset.getAssetType().equals("PRIVATE_DOCUMENT")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Private documents do not use public media moderation");
        }
        String status = normalize(requestedStatus);
        if (!List.of("APPROVED", "REJECTED", "HIDDEN").contains(status)) {
            throw badRequest("Media status must be APPROVED, REJECTED, or HIDDEN");
        }
        if (!asset.isRightsConfirmed()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Usage rights must be confirmed before approval");
        if (status.equals("APPROVED") && !asset.getAssetType().equals("REVIEW_IMAGE")) {
            List<MediaAsset> prior = assets.findAllByAssetTypeAndOwnerKeyAndModerationStatusOrderBySortOrderAscIdAsc(
                    asset.getAssetType(), asset.getOwnerKey(), "APPROVED");
            for (MediaAsset old : prior) {
                if (!old.getId().equals(asset.getId())) {
                    old.setModerationStatus("HIDDEN");
                }
            }
        }
        asset.setModerationStatus(status);
        // Hidden and rejected assets retain their objects so moderation can be reversed.
        // Only an explicit deletion removes an unreferenced object.
        return MediaAssetResponse.from(asset);
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-categories", "catalog-brands", "catalog-products", "catalog-product",
            "storefront-homepage", "beauty-page", "admin-dashboard"}, allEntries = true)
    public void deleteHiddenAsset(long assetId) {
        MediaAsset asset = assets.findById(assetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Media asset not found"));
        if (asset.getAssetType().equals("PRIVATE_DOCUMENT") || asset.getModerationStatus().equals("APPROVED")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hide or reject the public media asset before deleting it");
        }
        String key = asset.getObjectKey();
        assets.delete(asset);
        scheduleDeleteIfOrphaned(key, asset.getId());
    }

    @Transactional(readOnly = true)
    public String approvedCategoryImage(Long categoryId) {
        return approvedImage("CATEGORY_IMAGE", Long.toString(categoryId));
    }

    @Transactional(readOnly = true)
    public Map<Long, String> approvedCategoryImages(List<Long> categoryIds) {
        return approvedImages("CATEGORY_IMAGE", categoryIds);
    }

    @Transactional(readOnly = true)
    public String approvedBrandLogo(Long brandId) {
        return approvedImage("BRAND_LOGO", Long.toString(brandId));
    }

    public boolean hasBrandMedia(Long brandId) {
        return assets.existsByAssetTypeAndOwnerKey("BRAND_LOGO", Long.toString(brandId));
    }

    @Transactional(readOnly = true)
    public Map<Long, String> approvedBrandLogos(List<Long> brandIds) {
        return approvedImages("BRAND_LOGO", brandIds);
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "storefront-homepage", key = "'home'")
    public List<StorefrontCampaignResponse> homepageCampaigns() {
        return campaigns("HOMEPAGE_PROMOTION", "home");
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "beauty-page", key = "'beauty'")
    public List<StorefrontCampaignResponse> beautyCampaigns() {
        return campaigns("BEAUTY_BANNER", "beauty");
    }

    @Transactional(readOnly = true)
    public List<String> approvedReviewImages(long reviewId) {
        List<MediaAsset> found = assets.findAllByAssetTypeAndOwnerKeyAndModerationStatusOrderBySortOrderAscIdAsc(
                "REVIEW_IMAGE", Long.toString(reviewId), "APPROVED");
        return found.stream().map(MediaAsset::getPublicUrl).toList();
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "admin-dashboard"}, allEntries = true)
    public void hideReviewImages(long reviewId) {
        List<MediaAsset> reviewImages = assets.findAllByAssetTypeAndOwnerKeyOrderByIdAsc(
                "REVIEW_IMAGE", Long.toString(reviewId));
        for (MediaAsset asset : reviewImages) {
            if (List.of("PENDING", "APPROVED").contains(asset.getModerationStatus())) {
                asset.setModerationStatus("HIDDEN");
                scheduleDeleteIfOrphaned(asset.getObjectKey(), asset.getId());
            }
        }
    }

    private List<StorefrontCampaignResponse> campaigns(String type, String placement) {
        return assets.findAllByAssetTypeAndOwnerKeyAndModerationStatusOrderBySortOrderAscIdAsc(type, placement, "APPROVED")
                .stream().map(StorefrontCampaignResponse::from).toList();
    }

    private String approvedImage(String type, String ownerKey) {
        return assets.findFirstByAssetTypeAndOwnerKeyAndModerationStatusOrderByIdDesc(type, ownerKey, "APPROVED")
                .map(this::catalogueImageUrl).orElse(null);
    }

    private String catalogueImageUrl(MediaAsset asset) {
        return "R2".equals(asset.getStorageProvider()) ? "/api/v1/media/public/" + asset.getId() : asset.getPublicUrl();
    }

    @Transactional(readOnly = true)
    public PublicImage readCatalogueImage(long id) {
        MediaAsset asset = assets.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found"));
        if (!"APPROVED".equals(asset.getModerationStatus())
                || !List.of("BRAND_LOGO", "CATEGORY_IMAGE").contains(asset.getAssetType())
                || !"R2".equals(asset.getStorageProvider())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found");
        }
        return new PublicImage(storage().readPublicImage(asset.getObjectKey()), asset.getContentType());
    }

    public record PublicImage(byte[] bytes, String contentType) {}

    private Map<Long, String> approvedImages(String type, List<Long> ownerIds) {
        if (ownerIds.isEmpty()) return Map.of();
        List<String> ownerKeys = ownerIds.stream().map(String::valueOf).toList();
        Map<Long, String> images = new LinkedHashMap<>();
        for (MediaAsset asset : assets.findAllByAssetTypeAndOwnerKeyInAndModerationStatusOrderByIdDesc(
                type, ownerKeys, "APPROVED")) {
            String publicUrl = catalogueImageUrl(asset);
            if (publicUrl == null || publicUrl.isBlank()) continue;
            try {
                images.putIfAbsent(Long.parseLong(asset.getOwnerKey()), publicUrl);
            } catch (NumberFormatException ignored) {
                // Ignore malformed legacy owner keys so public catalogue lists remain available.
            }
        }
        return Map.copyOf(images);
    }

    private String validateOwner(String type, String requestedOwnerKey) {
        String ownerKey = requestedOwnerKey == null ? "" : requestedOwnerKey.strip();
        if (type.equals("CATEGORY_IMAGE") || type.equals("BRAND_LOGO")) {
            long id;
            try { id = Long.parseLong(ownerKey); }
            catch (NumberFormatException invalid) { throw badRequest("Category and brand media owner must be a numeric ID"); }
            boolean exists = type.equals("CATEGORY_IMAGE") ? categories.existsById(id) : brands.findByIdForShare(id).isPresent();
            if (!exists) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media owner was not found");
            return Long.toString(id);
        }
        String expected = type.equals("BEAUTY_BANNER") ? "beauty" : "home";
        if (!ownerKey.equals(expected)) throw badRequest("Campaign placement must be '" + expected + "'");
        return expected;
    }

    private void requireAltAndRights(String altText, String sourceType, String sourceReference, boolean rightsConfirmed) {
        if (altText == null || altText.isBlank() || altText.strip().length() > 180) throw badRequest("Image alt text must be 1 to 180 characters");
        if (sourceType == null || !List.of("VERIFIED_PRODUCT", "SELLER_PROVIDED", "LICENSED_ILLUSTRATIVE", "AI_ILLUSTRATIVE", "CUSTOMER_UPLOAD").contains(normalize(sourceType))) {
            throw badRequest("Choose a supported image source type");
        }
        if (sourceReference == null || sourceReference.isBlank() || sourceReference.strip().length() > 500) {
            throw badRequest("Image source or provenance details must be 1 to 500 characters");
        }
        if (!rightsConfirmed) throw badRequest("Confirm that you have rights to publish this image");
    }

    private String safeTargetUrl(String value) {
        String target = cleanOptional(value);
        if (target == null) return null;
        if (target.length() > 1000) throw badRequest("Campaign target URL must be at most 1000 characters");
        try {
            URI uri = URI.create(target);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
                throw new IllegalArgumentException("unsafe URL");
            }
            return uri.toASCIIString();
        } catch (IllegalArgumentException invalid) {
            throw badRequest("Campaign target must be a valid HTTPS URL");
        }
    }

    private void cleanupOnRollback(MediaObjectStorage storage, String key) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == TransactionSynchronization.STATUS_ROLLED_BACK) {
                    // Public media keys are content-addressed and uploads may deduplicate to an
                    // object already used elsewhere. A rollback cannot prove this transaction
                    // created the object, so retain it rather than risk deleting shared media.
                    log.warn("R2 media upload rolled back; object retained because ownership is ambiguous");
                }
            }
        });
    }

    private void scheduleDeleteIfOrphaned(String key, long assetId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    if (!assets.existsByObjectKeyAndIdNot(key, assetId) && !products.existsByImagePublicId(key)) {
                        storage().deleteObject(key);
                    }
                } catch (RuntimeException error) {
                    log.warn("Managed media cleanup failed after metadata changed; object retained for review");
                }
            }
        });
    }

    private MediaObjectStorage storage() {
        MediaObjectStorage storage = storageProvider.getIfAvailable();
        if (storage == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "R2 media storage is not selected and configured on the server");
        return storage;
    }

    private String namespace(String type) {
        return switch (type) {
            case "CATEGORY_IMAGE" -> "category-images";
            case "BRAND_LOGO" -> "brand-logos";
            case "BEAUTY_BANNER" -> "beauty-banners";
            case "HOMEPAGE_PROMOTION" -> "homepage-promotions";
            default -> throw badRequest("This public media type is not supported");
        };
    }

    private String normalizeSourceType(String type) { return normalize(type); }
    private String normalize(String value) { return value == null ? "" : value.strip().toUpperCase(Locale.ROOT); }
    private String cleanOptional(String value) { return value == null || value.isBlank() ? null : value.strip(); }
    private ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
}
