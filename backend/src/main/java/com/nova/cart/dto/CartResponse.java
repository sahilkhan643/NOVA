package com.nova.cart.dto;

import com.nova.catalog.dto.ProductResponse;
import java.math.BigDecimal;
import java.util.List;

public record CartResponse(List<Item> items, BigDecimal subtotal, String currency) {
    public record Item(Long itemId, ProductResponse product, int quantity, BigDecimal lineTotal) {}
}
