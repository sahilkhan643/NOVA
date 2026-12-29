package com.nova.beautyimport.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "beauty_import_batches")
public class BeautyImportBatch {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_reference", nullable = false, length = 500)
    private String sourceReference;

    @Column(nullable = false, length = 24)
    private String status = "PENDING";

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;

    protected BeautyImportBatch() {}

    public BeautyImportBatch(String sourceReference, Long createdBy) {
        this.sourceReference = sourceReference;
        this.createdBy = createdBy;
    }

    public Long getId() { return id; }
    public String getSourceReference() { return sourceReference; }
    public String getStatus() { return status; }
    public Long getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void complete() { this.status = "COMPLETED"; this.completedAt = Instant.now(); }
}
