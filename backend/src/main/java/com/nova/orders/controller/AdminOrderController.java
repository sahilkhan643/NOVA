package com.nova.orders.controller;

import com.nova.orders.dto.AdminOrderResponse;
import com.nova.orders.dto.OrderStatusRequest;
import com.nova.orders.service.OrderService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/orders")
public class AdminOrderController {
    private final OrderService orders;

    public AdminOrderController(OrderService orders) { this.orders = orders; }

    @GetMapping
    public List<AdminOrderResponse> list() { return orders.adminList(); }

    @PatchMapping("/{orderId}/status")
    public AdminOrderResponse setStatus(@PathVariable Long orderId, @Valid @RequestBody OrderStatusRequest request) {
        return orders.adminSetStatus(orderId, request.status());
    }
}
