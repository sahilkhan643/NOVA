package com.nova.orders.dto;

import com.nova.orders.entity.CustomerOrder;
import com.nova.orders.entity.OrderItem;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import com.nova.orders.entity.OrderStatusHistory;

public record OrderResponse(Long id, String orderNumber, String status, String currency,
                            BigDecimal subtotal, BigDecimal total, Instant createdAt, List<Item> items,
                            List<StatusEvent> statusHistory) {
    public record Item(Long productId, String name, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {}
    public record StatusEvent(String status, String note, Instant createdAt) {}

    public static OrderResponse from(CustomerOrder order) {
        return new OrderResponse(order.getId(), order.getOrderNumber(), order.getStatus(), order.getCurrency(),
                order.getSubtotal(), order.getTotal(), order.getCreatedAt(), order.getItems().stream()
                .map(OrderResponse::itemFrom).toList(), order.getStatusHistory().stream()
                .map(OrderResponse::statusFrom).toList());
    }

    private static StatusEvent statusFrom(OrderStatusHistory event) {
        return new StatusEvent(event.getStatus(), event.getNote(), event.getCreatedAt());
    }

    private static Item itemFrom(OrderItem item) {
        return new Item(item.getProduct() == null ? null : item.getProduct().getId(), item.getProductName(),
                item.getQuantity(), item.getUnitPrice(), item.getLineTotal());
    }
}
