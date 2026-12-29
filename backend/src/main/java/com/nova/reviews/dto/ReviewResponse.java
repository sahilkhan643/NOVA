package com.nova.reviews.dto;

import com.nova.reviews.entity.Review;
import java.time.Instant;
import java.util.List;

public record ReviewResponse(Long id, Long productId, String productName, String authorName, int rating, String title, String body,
                             boolean verifiedPurchase, String status, Instant createdAt, long helpfulCount,
                             boolean helpfulByCurrentUser, boolean ownReview, List<String> images) {
    public static ReviewResponse from(Review review, long helpfulCount, boolean helpfulByCurrentUser,
                                     boolean ownReview, List<String> images) {
        String displayName = review.getUser().getDisplayName();
        String author = displayName.isBlank() ? "NOVA customer" : displayName;
        return new ReviewResponse(review.getId(), review.getProduct().getId(), review.getProduct().getName(),
                author, review.getRating(), review.getTitle(), review.getBody(),
                review.isVerifiedPurchase(), review.getStatus(), review.getCreatedAt(), helpfulCount,
                helpfulByCurrentUser, ownReview, images);
    }
}
