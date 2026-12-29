package com.nova.orders.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OrderStatusRequest(@NotBlank @Pattern(regexp = "CONFIRMED|FULFILLED|CANCELLED") String status) {}
