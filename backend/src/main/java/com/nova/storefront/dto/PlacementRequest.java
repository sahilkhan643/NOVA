package com.nova.storefront.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PlacementRequest(
        @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED|ARCHIVED") String publicationStatus,
        boolean showOnHomepage, boolean showOnCategory, boolean showOnBrand,
        @Min(0) @Max(1000000) int displayPriority, Instant scheduledPublishAt,
        @Size(max = 100) List<@Positive Long> sectionIds,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal offerPrice,
        Instant offerStartAt, Instant offerEndAt, @Size(max = 200) String offerSource) {}
