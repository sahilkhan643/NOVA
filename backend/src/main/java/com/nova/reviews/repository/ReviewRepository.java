package com.nova.reviews.repository;

import com.nova.reviews.entity.Review;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    Page<Review> findByProduct_IdAndStatusOrderByCreatedAtDesc(Long productId, String status, Pageable pageable);
    List<Review> findTop100ByProduct_IdAndStatusOrderByCreatedAtDesc(Long productId, String status);
    Page<Review> findByStatusOrderByCreatedAtAsc(String status, Pageable pageable);
    Optional<Review> findByIdAndStatus(Long id, String status);
    Optional<Review> findByIdAndUser_IdAndProduct_Id(Long id, Long userId, Long productId);
    boolean existsByUser_IdAndProduct_Id(Long userId, Long productId);
    long countByStatus(String status);

    @Query("select avg(r.rating) as averageRating, count(r) as reviewCount from Review r where r.product.id = :productId and r.status = 'APPROVED'")
    ReviewStats approvedStats(@Param("productId") Long productId);

    interface ReviewStats {
        Double getAverageRating();
        Long getReviewCount();
    }
}
