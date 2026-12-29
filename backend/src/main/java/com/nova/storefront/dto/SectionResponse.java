package com.nova.storefront.dto;
import com.nova.catalog.dto.ProductResponse;
import java.util.List;
public record SectionResponse(Long id, String title, String slug, String description, String sectionType,
    String selectionMode, int displayOrder, boolean active, int maxProducts, String layoutType,
    SectionRequest.Configuration configuration, List<ProductResponse> products) {}
