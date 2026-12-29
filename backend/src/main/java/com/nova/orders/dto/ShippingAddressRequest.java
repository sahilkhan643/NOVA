package com.nova.orders.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ShippingAddressRequest(
        @NotBlank @Size(max = 120) String recipientName,
        @NotBlank @Size(max = 220) String line1,
        @Size(max = 220) String line2,
        @NotBlank @Size(max = 120) String city,
        @NotBlank @Size(max = 120) String region,
        @NotBlank @Size(max = 20) String postalCode,
        @NotBlank @Size(min = 2, max = 2) String country) {}
