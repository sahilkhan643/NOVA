package com.nova.storefront.repository;
import com.nova.storefront.entity.ProductPlacement;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ProductPlacementRepository extends JpaRepository<ProductPlacement,Long> {
    List<ProductPlacement> findAllByProductId(Long id);
    List<ProductPlacement> findAllBySectionIdOrderByDisplayPriorityAscProductIdAsc(Long id);
    void deleteByProductIdAndSectionId(Long productId, Long sectionId);
    boolean existsByProductIdAndSectionId(Long productId, Long sectionId);
    void deleteBySectionId(Long sectionId);
}
