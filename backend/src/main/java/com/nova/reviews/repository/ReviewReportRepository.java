package com.nova.reviews.repository;

import com.nova.reviews.entity.ReviewReport;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewReportRepository extends JpaRepository<ReviewReport, Long> {
    Page<ReviewReport> findByStatusOrderByCreatedAtAsc(String status, Pageable pageable);
    Optional<ReviewReport> findByReview_IdAndUser_Id(Long reviewId, Long userId);
}
