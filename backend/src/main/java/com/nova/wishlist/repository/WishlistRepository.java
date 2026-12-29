package com.nova.wishlist.repository;

import com.nova.wishlist.entity.WishlistItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WishlistRepository extends JpaRepository<WishlistItem, Long> {
    List<WishlistItem> findByUser_IdOrderByCreatedAtDesc(Long userId);
    Optional<WishlistItem> findByUser_IdAndProduct_Id(Long userId, Long productId);
}
