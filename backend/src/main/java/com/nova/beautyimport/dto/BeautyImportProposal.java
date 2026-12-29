package com.nova.beautyimport.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record BeautyImportProposal(
        @NotBlank @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") @Size(max = 180) String slug,
        @NotBlank @Size(max = 180) String name,
        @NotBlank @Size(max = 120) String brand,
        @NotBlank @Size(max = 120) String categorySlug,
        @NotBlank @Size(max = 5000) String description,
        @Size(max = 500) String featureSummary,
        @Size(max = 1000) String externalProductUrl,
        @Size(max = 1000) String externalImageUrl,
        @DecimalMin(value = "0.01") BigDecimal proposedPrice,
        @Pattern(regexp = "[A-Za-z]{3}") String proposedCurrency,
        Integer proposedStockQuantity) {}
