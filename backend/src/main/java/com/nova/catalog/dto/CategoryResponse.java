package com.nova.catalog.dto;

import com.nova.catalog.entity.Category;

public record CategoryResponse(Long id, String slug, String name, Long parentId, boolean active, String imageUrl)
        implements java.io.Serializable {
    public static CategoryResponse from(Category category, String imageUrl) {
        return new CategoryResponse(category.getId(), category.getSlug(), category.getName(), category.getParentId(), category.isActive(), imageUrl);
    }
}
