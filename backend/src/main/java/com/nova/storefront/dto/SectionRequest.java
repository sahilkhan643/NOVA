package com.nova.storefront.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record SectionRequest(
    @NotBlank @Size(max=120) String title,
    @NotBlank @Size(max=100) @Pattern(regexp="[a-z0-9]+(?:-[a-z0-9]+)*") String slug,
    @Size(max=500) String description,
    @NotBlank @Pattern(regexp="NEW_ARRIVALS|FEATURED|TRENDING|BEST_SELLERS|SPECIAL_OFFERS|SHOP_BY_CATEGORY|SHOP_BY_BRAND|CUSTOM_COLLECTION") String sectionType,
    @NotBlank @Pattern(regexp="AUTO|MANUAL|CATEGORY|BRAND") String selectionMode,
    @Min(0) @Max(1000000) int displayOrder, boolean active,
    @Min(1) @Max(48) int maxProducts,
    @NotBlank @Pattern(regexp="GRID|CAROUSEL") String layoutType,
    @Valid Configuration configuration) {
    public record Configuration(@Min(1) @Max(365) Integer newArrivalDays, @Min(1) @Max(365) Integer windowDays,
        @Size(max=120) String targetSlug, @Size(max=200) String seeAllPath) {}
}
