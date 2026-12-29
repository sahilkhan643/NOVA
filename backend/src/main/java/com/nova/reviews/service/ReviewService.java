package com.nova.reviews.service;

import com.nova.auth.entity.UserAccount;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.catalog.dto.PageResponse;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import com.nova.reviews.dto.ReviewRequest;
import com.nova.reviews.dto.ReviewResponse;
import com.nova.reviews.dto.ReviewHelpfulResponse;
import com.nova.reviews.dto.ReviewReportRequest;
import com.nova.reviews.dto.ReviewReportResponse;
import com.nova.reviews.entity.Review;
import com.nova.reviews.entity.ReviewHelpfulVote;
import com.nova.reviews.entity.ReviewReport;
import com.nova.reviews.repository.ReviewHelpfulVoteRepository;
import com.nova.reviews.repository.PurchasedProductRepository;
import com.nova.reviews.repository.ReviewRepository;
import com.nova.reviews.repository.ReviewReportRepository;
import com.nova.images.service.MediaAssetService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class ReviewService {
    private final ReviewRepository reviews;
    private final PurchasedProductRepository purchases;
    private final ProductRepository products;
    private final UserAccountRepository users;
    private final ReviewHelpfulVoteRepository helpfulVotes;
    private final ReviewReportRepository reports;
    private final MediaAssetService mediaAssets;

    public ReviewService(ReviewRepository reviews, PurchasedProductRepository purchases,
                         ProductRepository products, UserAccountRepository users,
                         ReviewHelpfulVoteRepository helpfulVotes, ReviewReportRepository reports,
                         MediaAssetService mediaAssets) {
        this.reviews = reviews;
        this.purchases = purchases;
        this.products = products;
        this.users = users;
        this.helpfulVotes = helpfulVotes;
        this.reports = reports;
        this.mediaAssets = mediaAssets;
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> publicReviews(Long productId, int page, int size, Long viewerId) {
        requireProduct(productId);
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        return PageResponse.from(reviews.findByProduct_IdAndStatusOrderByCreatedAtDesc(productId, "APPROVED",
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(review -> response(review, viewerId)));
    }

    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "admin-dashboard"}, allEntries = true)
    public ReviewResponse submit(Long userId, Long productId, ReviewRequest request) {
        Product product = requireProduct(productId);
        if (!purchases.existsByProduct_IdAndOrder_User_IdAndOrder_StatusIn(productId, userId,
                List.of("PLACED", "CONFIRMED", "FULFILLED"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A placed order for this product is required to review it");
        }
        if (reviews.existsByUser_IdAndProduct_Id(userId, productId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already submitted a review for this product");
        }
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
        return response(reviews.save(new Review(product, user, request.rating(), request.title(), request.body())), userId);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewResponse> pending(int page, int size) {
        int safeSize = Math.max(1, Math.min(size, 50));
        return PageResponse.from(reviews.findByStatusOrderByCreatedAtAsc("PENDING",
                PageRequest.of(Math.max(0, page), safeSize, Sort.by(Sort.Direction.ASC, "createdAt")))
                .map(review -> response(review, null)));
    }

    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "admin-dashboard"}, allEntries = true)
    public ReviewResponse moderate(Long reviewId, String nextStatus) {
        String normalized = nextStatus == null ? "" : nextStatus.strip().toUpperCase();
        if (!normalized.equals("APPROVED") && !normalized.equals("REJECTED")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review status must be APPROVED or REJECTED");
        }
        Review review = reviews.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
        review.setStatus(normalized);
        if (normalized.equals("REJECTED")) mediaAssets.hideReviewImages(reviewId);
        refreshRating(review.getProduct());
        return response(review, null);
    }

    public ReviewHelpfulResponse markHelpful(Long userId, Long productId, Long reviewId) {
        Review review = approvedReview(reviewId);
        requireReviewProduct(review, productId);
        if (review.getUser().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot vote on your own review");
        }
        if (helpfulVotes.findByReview_IdAndUser_Id(reviewId, userId).isEmpty()) {
            UserAccount user = requireUser(userId);
            helpfulVotes.save(new ReviewHelpfulVote(review, user));
        }
        return helpfulResponse(reviewId, userId);
    }

    public ReviewHelpfulResponse removeHelpful(Long userId, Long productId, Long reviewId) {
        requireReviewProduct(approvedReview(reviewId), productId);
        helpfulVotes.findByReview_IdAndUser_Id(reviewId, userId).ifPresent(helpfulVotes::delete);
        return helpfulResponse(reviewId, userId);
    }

    public ReviewReportResponse report(Long userId, Long productId, Long reviewId, ReviewReportRequest request) {
        Review review = approvedReview(reviewId);
        requireReviewProduct(review, productId);
        if (review.getUser().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot report your own review");
        }
        if (reports.findByReview_IdAndUser_Id(reviewId, userId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reported this review");
        }
        return ReviewReportResponse.from(reports.save(new ReviewReport(review, requireUser(userId), request.reason(), request.details())));
    }

    @Transactional(readOnly = true)
    public PageResponse<ReviewReportResponse> pendingReports(int page, int size) {
        int safeSize = Math.max(1, Math.min(size, 50));
        return PageResponse.from(reports.findByStatusOrderByCreatedAtAsc("PENDING",
                PageRequest.of(Math.max(0, page), safeSize, Sort.by(Sort.Direction.ASC, "createdAt")))
                .map(ReviewReportResponse::from));
    }

    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "admin-dashboard"}, allEntries = true)
    public ReviewReportResponse moderateReport(Long reportId, String decision) {
        String normalized = decision == null ? "" : decision.strip().toUpperCase();
        if (!normalized.equals("DISMISS") && !normalized.equals("REMOVE_REVIEW")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Decision must be DISMISS or REMOVE_REVIEW");
        }
        ReviewReport report = reports.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review report not found"));
        if (!report.getStatus().equals("PENDING")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This report has already been handled");
        }
        if (normalized.equals("DISMISS")) {
            report.setStatus("DISMISSED");
        } else {
            report.setStatus("REVIEW_REMOVED");
            Review review = report.getReview();
            review.setStatus("REJECTED");
            mediaAssets.hideReviewImages(review.getId());
            refreshRating(review.getProduct());
        }
        return ReviewReportResponse.from(report);
    }

    private ReviewResponse response(Review review, Long viewerId) {
        long count = helpfulVotes.countByReview_Id(review.getId());
        boolean voted = viewerId != null && helpfulVotes.findByReview_IdAndUser_Id(review.getId(), viewerId).isPresent();
        boolean ownReview = viewerId != null && review.getUser().getId().equals(viewerId);
        List<String> images = review.getStatus().equals("APPROVED")
                ? mediaAssets.approvedReviewImages(review.getId())
                : List.of();
        return ReviewResponse.from(review, count, voted, ownReview, images);
    }

    private ReviewHelpfulResponse helpfulResponse(Long reviewId, Long userId) {
        return new ReviewHelpfulResponse(helpfulVotes.countByReview_Id(reviewId),
                helpfulVotes.findByReview_IdAndUser_Id(reviewId, userId).isPresent());
    }

    private Review approvedReview(Long reviewId) {
        return reviews.findByIdAndStatus(reviewId, "APPROVED")
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Approved review not found"));
    }

    private void requireReviewProduct(Review review, Long productId) {
        if (!review.getProduct().getId().equals(productId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Approved review not found");
        }
    }

    private UserAccount requireUser(Long userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
    }

    private Product requireProduct(Long productId) {
        return products.findById(productId).filter(Product::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private void refreshRating(Product product) {
        var stats = reviews.approvedStats(product.getId());
        Double rawAverage = stats.getAverageRating();
        long count = stats.getReviewCount();
        BigDecimal average = rawAverage == null ? null : new BigDecimal(rawAverage.toString()).setScale(1, RoundingMode.HALF_UP);
        product.setReviewStats(average, Math.toIntExact(count));
    }
}
