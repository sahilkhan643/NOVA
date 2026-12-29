package com.nova.beautyimport.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "beauty_import_items")
public class BeautyImportItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "batch_id", nullable = false)
    private Long batchId;

    @Column(nullable = false, length = 180)
    private String slug;

    @Column(nullable = false, length = 180)
    private String name;

    @Column(nullable = false, length = 120)
    private String brand;

    @Column(name = "category_slug", nullable = false, length = 120)
    private String categorySlug;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(name = "feature_summary", length = 500)
    private String featureSummary;

    @Column(name = "external_product_url", length = 1000)
    private String externalProductUrl;

    @Column(name = "external_image_url", length = 1000)
    private String externalImageUrl;

    @Column(name = "proposed_price", precision = 12, scale = 2)
    private BigDecimal proposedPrice;

    @Column(name = "proposed_currency", nullable = false, length = 3)
    private String proposedCurrency;

    @Column(name = "proposed_stock_quantity")
    private Integer proposedStockQuantity;

    @Column(name = "verified_price", precision = 12, scale = 2)
    private BigDecimal verifiedPrice;

    @Column(name = "verified_currency", length = 3)
    private String verifiedCurrency;

    @Column(name = "verified_stock_quantity")
    private Integer verifiedStockQuantity;

    @Column(name = "price_source_reference", length = 500)
    private String priceSourceReference;

    @Column(name = "stock_source_reference", length = 500)
    private String stockSourceReference;

    @Column(nullable = false, length = 24)
    private String status = "PENDING";

    @Column(name = "imported_product_id")
    private Long importedProductId;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected BeautyImportItem() {}

    public BeautyImportItem(Long batchId, String slug, String name, String brand, String categorySlug,
                            String description, String featureSummary, String externalProductUrl,
                            String externalImageUrl, BigDecimal proposedPrice, String proposedCurrency,
                            Integer proposedStockQuantity) {
        this.batchId = batchId;
        this.slug = slug;
        this.name = name;
        this.brand = brand;
        this.categorySlug = categorySlug;
        this.description = description;
        this.featureSummary = featureSummary;
        this.externalProductUrl = externalProductUrl;
        this.externalImageUrl = externalImageUrl;
        this.proposedPrice = proposedPrice;
        this.proposedCurrency = proposedCurrency;
        this.proposedStockQuantity = proposedStockQuantity;
    }

    public Long getId() { return id; }
    public Long getBatchId() { return batchId; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public String getBrand() { return brand; }
    public String getCategorySlug() { return categorySlug; }
    public String getDescription() { return description; }
    public String getFeatureSummary() { return featureSummary; }
    public String getExternalProductUrl() { return externalProductUrl; }
    public String getExternalImageUrl() { return externalImageUrl; }
    public BigDecimal getProposedPrice() { return proposedPrice; }
    public String getProposedCurrency() { return proposedCurrency; }
    public Integer getProposedStockQuantity() { return proposedStockQuantity; }
    public BigDecimal getVerifiedPrice() { return verifiedPrice; }
    public String getVerifiedCurrency() { return verifiedCurrency; }
    public Integer getVerifiedStockQuantity() { return verifiedStockQuantity; }
    public String getPriceSourceReference() { return priceSourceReference; }
    public String getStockSourceReference() { return stockSourceReference; }
    public String getStatus() { return status; }
    public Long getImportedProductId() { return importedProductId; }
    public Long getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void markImported(BigDecimal price, String currency, int stock, String priceSource,
                             String stockSource, Long reviewer, Long productId) {
        this.verifiedPrice = price;
        this.verifiedCurrency = currency;
        this.verifiedStockQuantity = stock;
        this.priceSourceReference = priceSource;
        this.stockSourceReference = stockSource;
        this.status = "IMPORTED";
        this.reviewedBy = reviewer;
        this.reviewedAt = Instant.now();
        this.importedProductId = productId;
    }

    public void reject(Long reviewer) {
        this.status = "REJECTED";
        this.reviewedBy = reviewer;
        this.reviewedAt = Instant.now();
    }
}
