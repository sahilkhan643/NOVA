package com.nova.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Table;

@Entity
@Table(name = "categories")
public class Category {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false)
    private boolean active;
    @Column(name="show_on_storefront", nullable=false) private boolean showOnStorefront = true;

    @Column(name = "parent_id")
    private Long parentId;

    protected Category() {}

    public Long getId() { return id; }
    public String getSlug() { return slug; }
    public String getName() { return name; }
    public boolean isActive() { return active; }
    public boolean isShowOnStorefront() { return showOnStorefront; }
    public void setShowOnStorefront(boolean value) { showOnStorefront = value; }
    public Long getParentId() { return parentId; }

    public Category(String slug, String name, Long parentId) {
        this.slug = slug;
        this.name = name;
        this.parentId = parentId;
        this.active = true;
    }

    public void update(String slug, String name, Long parentId) {
        this.slug = slug;
        this.name = name;
        this.parentId = parentId;
    }

    public void setActive(boolean active) { this.active = active; }
}
