package com.nova.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "brands")
public class Brand {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 120)
    private String slug;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "website_url", length = 500)
    private String websiteUrl;

    @Column(nullable = false)
    private boolean active;
    @Column(name="show_on_storefront", nullable=false) private boolean showOnStorefront = true;

    protected Brand() {}

    public Brand(String slug, String name, String websiteUrl) {
        this.slug = slug;
        this.name = name;
        this.websiteUrl = websiteUrl;
        this.active = true;
    }

    public Long getId() { return id; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public String getWebsiteUrl() { return websiteUrl; }
    public boolean isActive() { return active; }
    public boolean isShowOnStorefront() { return showOnStorefront; }
    public void setShowOnStorefront(boolean value) { showOnStorefront = value; }
    public void update(String slug, String name, String websiteUrl) {
        this.slug = slug;
        this.name = name;
        this.websiteUrl = websiteUrl;
    }
    public void setActive(boolean active) { this.active = active; }
}
