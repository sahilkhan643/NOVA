package com.nova.orders.dto;

import com.nova.orders.entity.CustomerOrder;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AdminOrderResponse(Long id, String orderNumber, String status, String customerName,
                                 String customerEmail, String currency, BigDecimal total,
                                 Instant createdAt, List<OrderResponse.Item> items) {
    public static AdminOrderResponse from(CustomerOrder order) {
        String displayName = order.getUser().getDisplayName();
        return new AdminOrderResponse(order.getId(), order.getOrderNumber(), order.getStatus(),
                displayName.isBlank() ? "NOVA customer" : displayName, order.getUser().getEmail(),
                order.getCurrency(), order.getTotal(), order.getCreatedAt(), order.getItems().stream()
                .map(item -> new OrderResponse.Item(item.getProduct() == null ? null : item.getProduct().getId(),
                        item.getProductName(), item.getQuantity(), item.getUnitPrice(), item.getLineTotal())).toList());
    }
}
