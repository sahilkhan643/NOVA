package com.nova.social.repository;

import com.nova.social.entity.SharedProduct;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SharedProductRepository extends JpaRepository<SharedProduct, Long> {
    List<SharedProduct> findTop100ByGroup_IdOrderByCreatedAtDesc(Long groupId);
    boolean existsByGroup_IdAndProduct_Id(Long groupId, Long productId);
    long deleteByGroup_IdAndProduct_Id(Long groupId, Long productId);
}
