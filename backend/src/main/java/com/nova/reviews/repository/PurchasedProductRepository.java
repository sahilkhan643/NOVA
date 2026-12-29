package com.nova.reviews.repository;

import com.nova.orders.entity.OrderItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchasedProductRepository extends JpaRepository<OrderItem, Long> {
    boolean existsByProduct_IdAndOrder_User_IdAndOrder_StatusIn(Long productId, Long userId, List<String> statuses);
}
