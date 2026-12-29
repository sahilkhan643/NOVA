package com.nova.ai.service;

import com.nova.ai.dto.OrderSupportRequest;
import com.nova.ai.dto.OrderSupportResponse;
import com.nova.orders.entity.CustomerOrder;
import com.nova.orders.repository.OrderRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderSupportService {
    private final OrderRepository orders;
    private final RestClient client;

    public OrderSupportService(OrderRepository orders, AiHttpClientFactory clients,
                               @Value("${nova.ai.base-url}") String aiBaseUrl) {
        this.orders = orders; this.client = clients.create(aiBaseUrl);
    }

    @Transactional(readOnly = true)
    public OrderSupportResponse answer(Long userId, Long orderId, String question) {
        CustomerOrder order = orders.findByIdAndUser_Id(orderId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        List<SupportItem> items = order.getItems().stream().map(item -> new SupportItem(item.getProductName(),
                item.getQuantity(), item.getUnitPrice(), item.getLineTotal())).toList();
        try {
            return client.post().uri("/api/v1/order-support/answer")
                    .body(new InternalSupportRequest(order.getOrderNumber(), order.getStatus(), order.getCurrency(),
                            order.getTotal(), order.getCreatedAt().toString(), items, question.strip()))
                    .retrieve().body(OrderSupportResponse.class);
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Order support is temporarily unavailable", error);
        }
    }

    private record SupportItem(String name, int quantity, java.math.BigDecimal unitPrice,
                               java.math.BigDecimal lineTotal) {}
    private record InternalSupportRequest(String orderNumber, String status, String currency,
                                          java.math.BigDecimal total, String createdAt,
                                          List<SupportItem> items, String question) {}
}
