package com.nova.orders.service;

import com.nova.auth.entity.UserAccount;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.cart.entity.Cart;
import com.nova.cart.entity.CartItem;
import com.nova.cart.repository.CartRepository;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import com.nova.orders.dto.OrderResponse;
import com.nova.orders.dto.OrderReceiptResponse;
import com.nova.orders.dto.AdminOrderResponse;
import com.nova.orders.dto.PlaceOrderRequest;
import com.nova.orders.entity.CustomerOrder;
import com.nova.orders.entity.OrderItem;
import com.nova.orders.repository.OrderRepository;
import com.nova.notifications.service.NotificationService;
import com.nova.rewards.service.RewardsService;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class OrderService {
    private final OrderRepository orders;
    private final CartRepository carts;
    private final UserAccountRepository users;
    private final ProductRepository products;
    private final ObjectMapper objectMapper;
    private final NotificationService notifications;
    private final RewardsService rewards;
    private final SecureRandom random = new SecureRandom();

    public OrderService(OrderRepository orders, CartRepository carts, UserAccountRepository users,
                        ProductRepository products, ObjectMapper objectMapper, NotificationService notifications,
                        RewardsService rewards) {
        this.orders = orders; this.carts = carts; this.users = users; this.products = products;
        this.objectMapper = objectMapper; this.notifications = notifications; this.rewards = rewards;
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "admin-dashboard"}, allEntries = true)
    public OrderResponse place(Long userId, String idempotencyKey, PlaceOrderRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 120) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid Idempotency-Key header is required");
        }
        CustomerOrder existing = orders.findByUser_IdAndIdempotencyKey(userId, idempotencyKey).orElse(null);
        if (existing != null) return OrderResponse.from(existing);
        Cart cart = carts.findByUser_Id(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Your cart is empty"));
        if (cart.getItems().isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Your cart is empty");
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));

        List<PreparedItem> prepared = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        String currency = null;
        // Acquire product locks in the same order for placement and restocking.
        for (CartItem line : cart.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId())).toList()) {
            Product product = products.findByIdForUpdate(line.getProduct().getId())
                    .filter(Product::isActive).orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "A product in your cart is no longer available"));
            if (product.getStockQuantity() < line.getQuantity()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A product in your cart no longer has the requested quantity");
            }
            if (currency != null && !currency.equals(product.getCurrency())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Cart items must use one currency");
            }
            currency = product.getCurrency();
            BigDecimal unitPrice = product.currentPrice(java.time.Instant.now());
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(line.getQuantity()));
            subtotal = subtotal.add(lineTotal);
            prepared.add(new PreparedItem(product, line.getQuantity(), lineTotal, snapshot(product, unitPrice)));
        }

        String addressSnapshot = writeJson(request.shippingAddress());
        CustomerOrder order = new CustomerOrder(user, orderNumber(), idempotencyKey, "PLACED", currency, subtotal, addressSnapshot);
        order.addStatusHistory("PLACED", "Order record created. No payment was processed.");
        for (PreparedItem item : prepared) {
            item.product().setStockQuantity(item.product().getStockQuantity() - item.quantity());
            order.addItem(new OrderItem(item.product(), item.snapshot(), item.product().getName(), item.quantity(),
                    item.lineTotal().divide(java.math.BigDecimal.valueOf(item.quantity())), item.lineTotal()));
        }
        CustomerOrder saved = orders.save(order);
        cart.clearItems();
        carts.save(cart);
        notifications.publish(user, "ORDER_PLACED", "Order record created",
                order.getOrderNumber() + " was saved. No payment was processed.");
        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> list(Long userId) {
        return orders.findAllByUser_IdOrderByCreatedAtDesc(userId).stream().map(OrderResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long userId, Long orderId) {
        return orders.findByIdAndUser_Id(orderId, userId).map(OrderResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    @Transactional(readOnly = true)
    public OrderReceiptResponse receipt(Long userId, Long orderId) {
        CustomerOrder order = orders.findByIdAndUser_Id(orderId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        var address = objectMapper.readValue(order.getShippingAddressSnapshot(),
                com.nova.orders.dto.ShippingAddressRequest.class);
        List<OrderReceiptResponse.Item> items = order.getItems().stream()
                .map(item -> new OrderReceiptResponse.Item(item.getProductName(), item.getQuantity(),
                        item.getUnitPrice(), item.getLineTotal())).toList();
        return new OrderReceiptResponse(order.getId(), order.getOrderNumber(), order.getStatus(),
                order.getCreatedAt(), order.getCurrency(), order.getSubtotal(), order.getTotal(), address, items,
                "No payment was processed for this order record.",
                "Shipping, taxes, discounts and other charges are excluded.");
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "admin-dashboard"}, allEntries = true)
    public OrderResponse cancel(Long userId, Long orderId) {
        CustomerOrder order = orders.findOwnedForUpdate(orderId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!order.getStatus().equals("PLACED")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order can no longer be cancelled");
        }
        restock(order);
        order.setStatus("CANCELLED");
        order.addStatusHistory("CANCELLED", "Customer cancelled the order before confirmation.");
        notifications.publish(order.getUser(), "ORDER_CANCELLED", "Order record cancelled",
                order.getOrderNumber() + " was cancelled. No payment was processed.");
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public List<AdminOrderResponse> adminList() {
        return orders.findTop200ByOrderByCreatedAtDesc().stream().map(AdminOrderResponse::from).toList();
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "admin-dashboard"}, allEntries = true)
    public AdminOrderResponse adminSetStatus(Long orderId, String requestedStatus) {
        CustomerOrder order = orders.findForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        String current = order.getStatus();
        String next = requestedStatus == null ? "" : requestedStatus.strip().toUpperCase();
        boolean valid = (current.equals("PLACED") && (next.equals("CONFIRMED") || next.equals("CANCELLED")))
                || (current.equals("CONFIRMED") && (next.equals("FULFILLED") || next.equals("CANCELLED")));
        if (!valid) throw new ResponseStatusException(HttpStatus.CONFLICT, "This order status transition is not allowed");
        if (next.equals("CANCELLED")) restock(order);
        order.setStatus(next);
        if (next.equals("FULFILLED")) rewards.awardForFulfilledOrder(order);
        order.addStatusHistory(next, switch (next) {
            case "CONFIRMED" -> "Administrator confirmed the order record. No payment was processed.";
            case "FULFILLED" -> "Administrator marked the local order record as fulfilled.";
            default -> "Administrator cancelled the order record. No payment was processed.";
        });
        notifications.publish(order.getUser(), "ORDER_STATUS_CHANGED", "Order status updated",
                order.getOrderNumber() + " is now " + next.toLowerCase() + ". No payment was processed.");
        return AdminOrderResponse.from(order);
    }

    private void restock(CustomerOrder order) {
        for (OrderItem item : order.getItems().stream().filter(line -> line.getProduct() != null)
                .sorted(Comparator.comparing(line -> line.getProduct().getId())).toList()) {
            if (item.getProduct() == null) continue;
            Product product = products.findByIdForUpdate(item.getProduct().getId()).orElse(null);
            if (product != null) {
                long restored = (long) product.getStockQuantity() + item.getQuantity();
                if (product.getStockQuantity() < 0 || item.getQuantity() < 1 || restored > Integer.MAX_VALUE) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Inventory cannot be restored safely");
                }
                product.setStockQuantity((int) restored);
            }
        }
    }

    private String snapshot(Product product, BigDecimal unitPrice) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("id", product.getId()); values.put("slug", product.getSlug());
        values.put("name", product.getName()); values.put("brand", product.getBrand());
        values.put("category", product.getCategorySlug()); values.put("description", product.getDescription());
        values.put("featureSummary", product.getFeatureSummary()); values.put("price", unitPrice);
        values.put("currency", product.getCurrency());
        return writeJson(values);
    }

    private String writeJson(Object value) { return objectMapper.writeValueAsString(value); }

    private String orderNumber() {
        byte[] bytes = new byte[8]; random.nextBytes(bytes);
        return "NOVA-" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes).toUpperCase();
    }

    private record PreparedItem(Product product, int quantity, BigDecimal lineTotal, String snapshot) {}
}
