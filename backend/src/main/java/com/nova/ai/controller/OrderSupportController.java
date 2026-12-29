package com.nova.ai.controller;

import com.nova.ai.dto.OrderSupportRequest;
import com.nova.ai.dto.OrderSupportResponse;
import com.nova.ai.service.OrderSupportService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders/{orderId}/support")
public class OrderSupportController {
    private final OrderSupportService support;
    public OrderSupportController(OrderSupportService support) { this.support = support; }

    @PostMapping
    public OrderSupportResponse ask(@AuthenticationPrincipal Jwt jwt, @PathVariable Long orderId,
                                    @Valid @RequestBody OrderSupportRequest request) {
        return support.answer(Long.parseLong(jwt.getSubject()), orderId, request.question());
    }
}
