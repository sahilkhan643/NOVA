package com.nova.reviews.repository;

import com.nova.reviews.entity.ReviewHelpfulVote;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewHelpfulVoteRepository extends JpaRepository<ReviewHelpfulVote, Long> {
    long countByReview_Id(Long reviewId);
    Optional<ReviewHelpfulVote> findByReview_IdAndUser_Id(Long reviewId, Long userId);
}
