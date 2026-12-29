package com.nova.address.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank @Size(max = 120) String recipientName,
        @NotBlank @Size(max = 220) String line1,
        @Size(max = 220) String line2,
        @NotBlank @Size(max = 120) String city,
        @NotBlank @Size(max = 120) String region,
        @NotBlank @Size(max = 20) String postalCode,
        @NotBlank @Pattern(regexp = "(?i)[A-Z]{2}") String country,
        boolean isDefault) {}
