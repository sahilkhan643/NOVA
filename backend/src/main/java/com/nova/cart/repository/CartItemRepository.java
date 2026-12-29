package com.nova.cart.repository;

import com.nova.cart.entity.CartItem;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    Optional<CartItem> findByIdAndCart_User_Id(Long id, Long userId);
    Optional<CartItem> findByCart_IdAndProduct_Id(Long cartId, Long productId);
}
