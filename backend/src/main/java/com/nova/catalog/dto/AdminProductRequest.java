package com.nova.catalog.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import jakarta.validation.Valid;
import com.nova.storefront.dto.PlacementRequest;

public record AdminProductRequest(
        @NotBlank @Size(max = 140) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") String slug,
        @NotBlank @Size(max = 180) String name,
        @NotBlank @Size(max = 120) String brand,
        @NotBlank @Size(max = 80) String categorySlug,
        @NotBlank @Size(max = 2000) String description,
        @Size(max = 1000) String featureSummary,
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @Min(0) @Max(1000000) int stockQuantity,
        @NotBlank @Size(max = 40) String imageTone,
        @NotBlank @Size(max = 200) String priceSource, @Valid PlacementRequest placement) {
    public AdminProductRequest(String slug, String name, String brand, String categorySlug, String description,
            String featureSummary, BigDecimal price, String currency, int stockQuantity, String imageTone, String priceSource) {
        this(slug,name,brand,categorySlug,description,featureSummary,price,currency,stockQuantity,imageTone,priceSource,null);
    }
}
