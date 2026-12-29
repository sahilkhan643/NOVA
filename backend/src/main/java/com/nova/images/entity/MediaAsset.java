package com.nova.images.entity;

import com.nova.images.service.MediaObjectStorage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "media_assets")
public class MediaAsset {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_type", nullable = false, length = 32)
    private String assetType;

    @Column(name = "owner_key", nullable = false, length = 120)
    private String ownerKey;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "storage_provider", nullable = false, length = 24)
    private String storageProvider;

    @Column(name = "bucket_name", nullable = false, length = 120)
    private String bucketName;

    @Column(name = "object_key", nullable = false, length = 300)
    private String objectKey;

    @Column(name = "public_url", length = 1200)
    private String publicUrl;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "byte_size", nullable = false)
    private long byteSize;

    @Column(nullable = false, length = 64)
    private String sha256;

    @Column(name = "alt_text", length = 180)
    private String altText;

    @Column(length = 180)
    private String title;

    @Column(name = "target_url", length = 1000)
    private String targetUrl;

    @Column(name = "source_type", length = 32)
    private String sourceType;

    @Column(name = "source_reference", length = 500)
    private String sourceReference;

    @Column(name = "rights_confirmed", nullable = false)
    private boolean rightsConfirmed;

    @Column(name = "moderation_status", nullable = false, length = 24)
    private String moderationStatus;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected MediaAsset() {}

    public MediaAsset(String assetType, String ownerKey, Long ownerUserId,
                      MediaObjectStorage.StoredObject object, String altText, String title,
                      String targetUrl, String sourceType, String sourceReference,
                      boolean rightsConfirmed, String status, int sortOrder, Long createdBy) {
        this.assetType = assetType;
        this.ownerKey = ownerKey;
        this.ownerUserId = ownerUserId;
        this.storageProvider = "R2";
        this.bucketName = object.bucket();
        this.objectKey = object.objectKey();
        this.publicUrl = object.publicUrl();
        this.contentType = object.contentType();
        this.byteSize = object.byteSize();
        this.sha256 = object.sha256();
        this.altText = altText;
        this.title = title;
        this.targetUrl = targetUrl;
        this.sourceType = sourceType;
        this.sourceReference = sourceReference;
        this.rightsConfirmed = rightsConfirmed;
        this.moderationStatus = status;
        this.sortOrder = sortOrder;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getAssetType() { return assetType; }
    public String getOwnerKey() { return ownerKey; }
    public Long getOwnerUserId() { return ownerUserId; }
    public String getStorageProvider() { return storageProvider; }
    public String getBucketName() { return bucketName; }
    public String getObjectKey() { return objectKey; }
    public String getPublicUrl() { return publicUrl; }
    public String getContentType() { return contentType; }
    public long getByteSize() { return byteSize; }
    public String getSha256() { return sha256; }
    public String getAltText() { return altText; }
    public String getTitle() { return title; }
    public String getTargetUrl() { return targetUrl; }
    public String getSourceType() { return sourceType; }
    public String getSourceReference() { return sourceReference; }
    public boolean isRightsConfirmed() { return rightsConfirmed; }
    public String getModerationStatus() { return moderationStatus; }
    public int getSortOrder() { return sortOrder; }
    public Long getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }

    public void setModerationStatus(String moderationStatus) { this.moderationStatus = moderationStatus; }
}
