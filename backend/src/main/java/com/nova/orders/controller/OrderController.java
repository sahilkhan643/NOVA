package com.nova.orders.controller;

import com.nova.orders.dto.OrderResponse;
import com.nova.orders.dto.OrderReceiptResponse;
import com.nova.orders.dto.PlaceOrderRequest;
import com.nova.orders.service.OrderService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {
    private final OrderService orders;
    public OrderController(OrderService orders) { this.orders = orders; }
    @PostMapping
    public OrderResponse place(@AuthenticationPrincipal Jwt jwt,
                               @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                               @Valid @RequestBody PlaceOrderRequest request) {
        return orders.place(userId(jwt), idempotencyKey, request);
    }
    @GetMapping
    public List<OrderResponse> list(@AuthenticationPrincipal Jwt jwt) { return orders.list(userId(jwt)); }
    @GetMapping("/{orderId}")
    public OrderResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orderId) {
        return orders.get(userId(jwt), orderId);
    }
    @GetMapping("/{orderId}/receipt")
    public OrderReceiptResponse receipt(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orderId) {
        return orders.receipt(userId(jwt), orderId);
    }
    @PostMapping("/{orderId}/cancel")
    public OrderResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orderId) {
        return orders.cancel(userId(jwt), orderId);
    }
    private Long userId(Jwt jwt) { return Long.valueOf(jwt.getSubject()); }
}
