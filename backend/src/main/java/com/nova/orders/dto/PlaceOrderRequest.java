package com.nova.orders.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record PlaceOrderRequest(@NotNull @Valid ShippingAddressRequest shippingAddress) {}
