package com.nova.storefront.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "homepage_sections")
public class HomepageSection {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable=false, length=120) private String title;
    @Column(nullable=false, unique=true, length=100) private String slug;
    @Column(nullable=false, length=500) private String description;
    @Column(name="section_type", nullable=false, length=32) private String sectionType;
    @Column(name="selection_mode", nullable=false, length=16) private String selectionMode;
    @Column(name="display_order", nullable=false) private int displayOrder;
    @Column(name="is_active", nullable=false) private boolean active;
    @Column(name="max_products", nullable=false) private int maxProducts;
    @Column(name="layout_type", nullable=false, length=16) private String layoutType;
    @Column(nullable=false, columnDefinition="text") private String configuration;
    @Column(name="created_at", nullable=false) private Instant createdAt = Instant.now();
    @Column(name="updated_at", nullable=false) private Instant updatedAt = Instant.now();
    public HomepageSection() {}
    public void setPreviewId(Long id) { this.id=id; }
    public void update(String title, String slug, String description, String type, String mode, int order,
                       boolean active, int max, String layout, String configuration) {
        this.title=title; this.slug=slug; this.description=description; this.sectionType=type;
        this.selectionMode=mode; this.displayOrder=order; this.active=active; this.maxProducts=max;
        this.layoutType=layout; this.configuration=configuration; this.updatedAt=Instant.now();
    }
    public void setActive(boolean active) { this.active=active; updatedAt=Instant.now(); }
    public void setDisplayOrder(int order) { displayOrder=order; updatedAt=Instant.now(); }
    public Long getId(){return id;} public String getTitle(){return title;} public String getSlug(){return slug;}
    public String getDescription(){return description;} public String getSectionType(){return sectionType;}
    public String getSelectionMode(){return selectionMode;} public int getDisplayOrder(){return displayOrder;}
    public boolean isActive(){return active;} public int getMaxProducts(){return maxProducts;}
    public String getLayoutType(){return layoutType;} public String getConfiguration(){return configuration;}
}
