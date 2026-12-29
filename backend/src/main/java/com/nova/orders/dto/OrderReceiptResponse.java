package com.nova.orders.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderReceiptResponse(Long orderId, String orderNumber, String status, Instant createdAt,
                                   String currency, BigDecimal subtotal, BigDecimal total,
                                   ShippingAddressRequest shippingAddress, List<Item> items,
                                   String paymentDisclosure, String excludedCharges) {
    public record Item(String name, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {}
}
