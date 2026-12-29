package com.nova.cart.service;

import com.nova.auth.entity.UserAccount;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.cart.dto.CartItemRequest;
import com.nova.cart.dto.CartQuantityRequest;
import com.nova.cart.dto.CartResponse;
import com.nova.cart.entity.Cart;
import com.nova.cart.entity.CartItem;
import com.nova.cart.repository.CartItemRepository;
import com.nova.cart.repository.CartRepository;
import com.nova.catalog.dto.ProductResponse;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class CartService {
    private final CartRepository carts;
    private final CartItemRepository items;
    private final UserAccountRepository users;
    private final ProductRepository products;

    public CartService(CartRepository carts, CartItemRepository items, UserAccountRepository users, ProductRepository products) {
        this.carts = carts; this.items = items; this.users = users; this.products = products;
    }

    @Transactional(readOnly = true)
    public CartResponse peek(Long userId) {
        return carts.findByUser_Id(userId).map(this::response)
                .orElseGet(() -> new CartResponse(List.of(), BigDecimal.ZERO, "INR"));
    }

    public CartResponse get(Long userId) { return response(getOrCreate(userId)); }

    public CartResponse add(Long userId, CartItemRequest request) {
        Cart cart = getOrCreate(userId);
        Product product = products.findById(request.productId())
                .filter(Product::isActive).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        CartItem current = items.findByCart_IdAndProduct_Id(cart.getId(), product.getId()).orElse(null);
        int quantity = request.quantity() + (current == null ? 0 : current.getQuantity());
        if (product.getStockQuantity() < quantity) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Requested quantity exceeds listed availability");
        }
        if (current == null) cart.addItem(new CartItem(product, quantity));
        else current.setQuantity(quantity);
        carts.save(cart);
        return response(cart);
    }

    public CartResponse update(Long userId, Long itemId, CartQuantityRequest request) {
        CartItem item = ownedItem(userId, itemId);
        if (request.quantity() > item.getProduct().getStockQuantity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Requested quantity exceeds listed availability");
        }
        item.setQuantity(request.quantity());
        return response(item.getCart());
    }

    public CartResponse remove(Long userId, Long itemId) {
        CartItem item = ownedItem(userId, itemId);
        Cart cart = item.getCart();
        cart.removeItem(item);
        return response(cart);
    }

    public Cart getOrCreate(Long userId) {
        return carts.findByUser_Id(userId).orElseGet(() -> {
            UserAccount user = users.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
            return carts.save(new Cart(user));
        });
    }

    public CartItem ownedItem(Long userId, Long itemId) {
        return items.findByIdAndCart_User_Id(itemId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found"));
    }

    private CartResponse response(Cart cart) {
        List<CartResponse.Item> lines = cart.getItems().stream().map(item -> {
            Product product = item.getProduct();
            return new CartResponse.Item(item.getId(), ProductResponse.from(product), item.getQuantity(),
                    product.currentPrice(java.time.Instant.now()).multiply(BigDecimal.valueOf(item.getQuantity())));
        }).toList();
        BigDecimal subtotal = lines.stream().map(CartResponse.Item::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        String currency = cart.getItems().isEmpty() ? "INR" : cart.getItems().get(0).getProduct().getCurrency();
        return new CartResponse(lines, subtotal, currency);
    }
}
