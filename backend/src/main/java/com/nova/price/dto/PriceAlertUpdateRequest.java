package com.nova.price.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import java.math.BigDecimal;

public record PriceAlertUpdateRequest(
        @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal targetPrice,
        Boolean active) {}
