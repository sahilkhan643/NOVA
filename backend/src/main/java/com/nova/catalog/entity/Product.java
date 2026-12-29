package com.nova.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.PreUpdate;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "products")
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 140)
    private String slug;

    @Column(nullable = false, length = 180)
    private String name;

    @Column(nullable = false, length = 120)
    private String brand;

    @Column(name = "category_slug", nullable = false, length = 80)
    private String categorySlug;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(name = "feature_summary", length = 1000)
    private String featureSummary;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "stock_quantity", nullable = false)
    private int stockQuantity;

    @Column(name = "rating_average", precision = 2, scale = 1)
    private BigDecimal ratingAverage;

    @Column(name = "review_count")
    private Integer reviewCount;

    @Column(name = "demo_record", nullable = false)
    private boolean demoRecord;

    @Column(name = "image_tone", nullable = false, length = 40)
    private String imageTone;

    @Column(name = "image_url", length = 1024)
    private String imageUrl;

    @Column(name = "image_public_id", length = 255)
    private String imagePublicId;

    @Column(name = "image_alt_text", length = 180)
    private String imageAltText;

    @Column(name = "image_source_type", nullable = false, length = 32)
    private String imageSourceType = "PLACEHOLDER";

    @Column(name = "image_source_reference", length = 500)
    private String imageSourceReference;

    @Column(name = "image_is_verified", nullable = false)
    private boolean imageVerified;

    @Column(name = "image_is_illustrative", nullable = false)
    private boolean imageIllustrative;

    @Column(name = "image_usage_rights_confirmed", nullable = false)
    private boolean imageUsageRightsConfirmed;

    @Column(name = "image_uploaded_by_user_id")
    private Long imageUploadedByUserId;

    @Column(name = "image_uploaded_at")
    private Instant imageUploadedAt;

    @Column(name = "image_status", nullable = false, length = 16)
    private String imageStatus = "NO_IMAGE";

    @Column(name = "image_moderation_status", nullable = false, length = 16)
    private String imageModerationStatus = "NOT_REVIEWED";

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "publication_status", nullable = false, length = 16)
    private String publicationStatus = "DRAFT";
    @Column(name = "show_on_homepage", nullable = false)
    private boolean showOnHomepage = true;
    @Column(name = "show_on_category", nullable = false)
    private boolean showOnCategory = true;
    @Column(name = "show_on_brand", nullable = false)
    private boolean showOnBrand = true;
    @Column(name = "display_priority", nullable = false)
    private int displayPriority = 100;
    @Column(name = "published_at") private Instant publishedAt;
    @Column(name = "scheduled_publish_at") private Instant scheduledPublishAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt = Instant.now();
    @Column(name = "price_source_record", length = 200) private String priceSourceRecord;
    @Column(name = "offer_price", precision = 12, scale = 2) private BigDecimal offerPrice;
    @Column(name = "offer_start_at") private Instant offerStartAt;
    @Column(name = "offer_end_at") private Instant offerEndAt;
    @Column(name = "offer_source", length = 200) private String offerSource;

    protected Product() {}

    public Product(String slug, String name, String brand, String categorySlug, String description,
                   String featureSummary, BigDecimal price, String currency, int stockQuantity, String imageTone) {
        this.slug = slug;
        this.name = name;
        this.brand = brand;
        this.categorySlug = categorySlug;
        this.description = description;
        this.featureSummary = featureSummary;
        this.price = price;
        this.currency = currency;
        this.stockQuantity = stockQuantity;
        this.imageTone = imageTone;
        this.active = false;
        this.demoRecord = false;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public String getBrand() { return brand; }
    public String getCategorySlug() { return categorySlug; }
    public String getDescription() { return description; }
    public String getFeatureSummary() { return featureSummary; }
    public BigDecimal getPrice() { return price; }
    public String getCurrency() { return currency; }
    public int getStockQuantity() { return stockQuantity; }
    public BigDecimal getRatingAverage() { return ratingAverage; }
    public Integer getReviewCount() { return reviewCount; }
    public boolean isDemoRecord() { return demoRecord; }
    public String getImageTone() { return imageTone; }
    public String getImageUrl() { return imageUrl; }
    public String getImagePublicId() { return imagePublicId; }
    public String getImageAltText() { return imageAltText; }
    public String getImageSourceType() { return imageSourceType; }
    public String getImageSourceReference() { return imageSourceReference; }
    public boolean isImageVerified() { return imageVerified; }
    public boolean isImageIllustrative() { return imageIllustrative; }
    public boolean isImageUsageRightsConfirmed() { return imageUsageRightsConfirmed; }
    public Long getImageUploadedByUserId() { return imageUploadedByUserId; }
    public Instant getImageUploadedAt() { return imageUploadedAt; }
    public String getImageStatus() { return imageStatus; }
    public String getImageModerationStatus() { return imageModerationStatus; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public String getPublicationStatus() { return publicationStatus; }
    public boolean isShowOnHomepage() { return showOnHomepage; }
    public boolean isShowOnCategory() { return showOnCategory; }
    public boolean isShowOnBrand() { return showOnBrand; }
    public int getDisplayPriority() { return displayPriority; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getScheduledPublishAt() { return scheduledPublishAt; }
    public String getPriceSourceRecord() { return priceSourceRecord; }
    public BigDecimal getOfferPrice() { return offerPrice; }
    public Instant getOfferStartAt() { return offerStartAt; }
    public Instant getOfferEndAt() { return offerEndAt; }
    public String getOfferSource() { return offerSource; }
    public BigDecimal currentPrice(Instant now) {
        return offerPrice != null && offerStartAt != null && offerEndAt != null
                && !now.isBefore(offerStartAt) && now.isBefore(offerEndAt) ? offerPrice : price;
    }
    public void setPriceSourceRecord(String source) { this.priceSourceRecord = source; }
    public void configurePlacement(String status, boolean home, boolean category, boolean brand, int priority,
                                   Instant scheduled, BigDecimal offer, Instant start, Instant end, String source, Instant now) {
        boolean wasPublished = "PUBLISHED".equals(publicationStatus);
        publicationStatus = status;
        showOnHomepage = home; showOnCategory = category; showOnBrand = brand; displayPriority = priority;
        scheduledPublishAt = "PUBLISHED".equals(status) ? scheduled : null;
        active = "PUBLISHED".equals(status) && (scheduled == null || !scheduled.isAfter(now));
        if ("PUBLISHED".equals(status) && (!wasPublished || publishedAt == null || (scheduled != null && scheduled.isAfter(now)))) {
            publishedAt = scheduled != null && scheduled.isAfter(now) ? scheduled : now;
        }
        offerPrice = offer; offerStartAt = start; offerEndAt = end; offerSource = source;
    }
    public void publishDue(Instant now) { active = true; if (publishedAt == null) publishedAt = now; }
    @PreUpdate void touchUpdatedAt() { updatedAt = Instant.now(); }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public void updateListing(String slug, String name, String brand, String categorySlug, String description,
                              String featureSummary, BigDecimal price, String currency, int stockQuantity, String imageTone) {
        this.slug = slug;
        this.name = name;
        this.brand = brand;
        this.categorySlug = categorySlug;
        this.description = description;
        this.featureSummary = featureSummary;
        this.price = price;
        this.currency = currency;
        this.stockQuantity = stockQuantity;
        this.imageTone = imageTone;
    }
    public void setActive(boolean active) {
        this.active = active;
        this.publicationStatus = active ? "PUBLISHED" : "ARCHIVED";
        this.scheduledPublishAt = null;
        if (active && publishedAt == null) publishedAt = Instant.now();
    }
    public void setProductImage(String imageUrl, String imagePublicId, String imageAltText, String sourceType,
                                String sourceReference, boolean verified, boolean illustrative,
                                boolean rightsConfirmed, Long uploaderId) {
        this.imageUrl = imageUrl;
        this.imagePublicId = imagePublicId;
        this.imageAltText = imageAltText;
        this.imageSourceType = sourceType;
        this.imageSourceReference = sourceReference;
        this.imageVerified = verified;
        this.imageIllustrative = illustrative;
        this.imageUsageRightsConfirmed = rightsConfirmed;
        this.imageUploadedByUserId = uploaderId;
        this.imageUploadedAt = Instant.now();
        this.imageModerationStatus = "PENDING";
        this.imageStatus = "HIDDEN";
    }
    public void clearProductImage() {
        this.imageUrl = null;
        this.imagePublicId = null;
        this.imageAltText = null;
        this.imageSourceType = "PLACEHOLDER";
        this.imageSourceReference = null;
        this.imageVerified = false;
        this.imageIllustrative = false;
        this.imageUsageRightsConfirmed = false;
        this.imageUploadedByUserId = null;
        this.imageUploadedAt = null;
        this.imageModerationStatus = "NOT_REVIEWED";
        this.imageStatus = "NO_IMAGE";
    }
    public void setImageStatus(String status) { this.imageStatus = status; }
    public void setImageModerationStatus(String status) {
        this.imageModerationStatus = status;
        this.imageStatus = "HIDDEN";
    }
    public void setReviewStats(BigDecimal ratingAverage, int reviewCount) {
        this.ratingAverage = ratingAverage;
        this.reviewCount = reviewCount;
    }
}
