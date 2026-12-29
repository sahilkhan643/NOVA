package com.nova.wishlist.service;

import com.nova.auth.entity.UserAccount;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.catalog.dto.ProductResponse;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import com.nova.wishlist.entity.WishlistItem;
import com.nova.wishlist.repository.WishlistRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class WishlistService {
    private final WishlistRepository wishlist;
    private final UserAccountRepository users;
    private final ProductRepository products;

    public WishlistService(WishlistRepository wishlist, UserAccountRepository users, ProductRepository products) {
        this.wishlist = wishlist;
        this.users = users;
        this.products = products;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> list(Long userId) {
        return wishlist.findByUser_IdOrderByCreatedAtDesc(userId).stream()
                .map(WishlistItem::getProduct)
                .filter(Product::isActive)
                .map(ProductResponse::from)
                .toList();
    }

    public void add(Long userId, Long productId) {
        if (wishlist.findByUser_IdAndProduct_Id(userId, productId).isPresent()) return;
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
        Product product = products.findById(productId).filter(Product::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        wishlist.save(new WishlistItem(user, product));
    }

    public void remove(Long userId, Long productId) {
        wishlist.findByUser_IdAndProduct_Id(userId, productId).ifPresent(wishlist::delete);
    }
}
