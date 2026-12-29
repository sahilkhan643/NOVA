package com.nova.assistant;

import com.nova.catalog.dto.ProductResponse;
import com.nova.cart.dto.CartItemRequest;
import com.nova.cart.service.CartService;
import com.nova.orders.service.OrderService;
import com.nova.price.service.PriceTrackingService;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class AssistantTools {
    private final AssistantRetrieval retrieval;
    private final PriceTrackingService prices;
    private final OrderService orders;
    private final CartService cart;

    public AssistantTools(AssistantRetrieval retrieval, PriceTrackingService prices, OrderService orders, CartService cart) {
        this.retrieval = retrieval; this.prices = prices; this.orders = orders; this.cart = cart;
    }

    public List<ProductResponse> searchProducts(String query) { return retrieval.retrieve(query, null); }
    public ProductResponse getProductDetails(Long id) { return retrieval.byId(id); }
    public List<ProductResponse> compareProducts(List<Long> ids) {
        return ids.stream().distinct().limit(4).map(retrieval::byId).toList();
    }
    public Object getPriceHistory(Long id) { retrieval.byId(id); return prices.history(id); }
    public boolean checkAvailability(Long id) { return retrieval.byId(id).inStock(); }
    public List<ProductResponse> getBudgetSuggestions(String query, BigDecimal budget) {
        return retrieval.retrieve(query, budget).stream().filter(ProductResponse::inStock).toList();
    }
    public Object getOrderStatus(Long userId, Long orderId) {
        return orderId == null ? orders.list(userId) : orders.get(userId, orderId);
    }
    public List<ProductResponse> suggestCartItems(Long userId) {
        var lines = cart.peek(userId).items();
        var existing = lines.stream().map(i -> i.product().id()).collect(java.util.stream.Collectors.toSet());
        return lines.stream().limit(3).flatMap(i -> retrieval.retrieve(i.product().category().replace('-', ' '), null).stream())
                .filter(p -> p.inStock() && !existing.contains(p.id())).distinct().limit(6).toList();
    }
    public com.nova.cart.dto.CartResponse getCart(Long userId) { return cart.peek(userId); }
    public Object addToCartAfterConfirmation(Long userId, Long productId) {
        return cart.add(userId, new CartItemRequest(productId, 1));
    }
}
