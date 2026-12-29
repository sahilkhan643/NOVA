package com.nova.beautyimport.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record BeautyImportApprovalRequest(
        @DecimalMin(value = "0.01") BigDecimal confirmedPrice,
        @NotBlank @Pattern(regexp = "[A-Za-z]{3}") String currency,
        @PositiveOrZero Integer confirmedStockQuantity,
        @NotBlank @Size(max = 500) String priceSourceReference,
        @NotBlank @Size(max = 500) String stockSourceReference,
        boolean priceConfirmed,
        boolean stockConfirmed) {}
