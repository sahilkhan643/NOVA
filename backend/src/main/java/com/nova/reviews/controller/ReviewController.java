package com.nova.reviews.controller;

import com.nova.catalog.dto.PageResponse;
import com.nova.reviews.dto.ReviewRequest;
import com.nova.reviews.dto.ReviewResponse;
import com.nova.reviews.dto.ReviewHelpfulResponse;
import com.nova.reviews.dto.ReviewReportRequest;
import com.nova.reviews.dto.ReviewReportResponse;
import com.nova.reviews.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import com.nova.images.dto.MediaAssetResponse;
import com.nova.images.service.MediaAssetService;

@RestController
@RequestMapping("/api/v1")
public class ReviewController {
    private final ReviewService reviews;
    private final MediaAssetService media;

    public ReviewController(ReviewService reviews, MediaAssetService media) {
        this.reviews = reviews;
        this.media = media;
    }

    @GetMapping("/products/{productId}/reviews")
    public PageResponse<ReviewResponse> list(@PathVariable Long productId,
                                             @AuthenticationPrincipal Jwt jwt,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "10") int size) {
        return reviews.publicReviews(productId, page, size, jwt == null ? null : Long.parseLong(jwt.getSubject()));
    }

    @PostMapping("/products/{productId}/reviews")
    public ReviewResponse submit(@AuthenticationPrincipal Jwt jwt, @PathVariable Long productId,
                                 @Valid @RequestBody ReviewRequest request) {
        return reviews.submit(Long.parseLong(jwt.getSubject()), productId, request);
    }

    @PostMapping(path = "/products/{productId}/reviews/{reviewId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public MediaAssetResponse uploadImage(@AuthenticationPrincipal Jwt jwt,
                                          @PathVariable long productId,
                                          @PathVariable long reviewId,
                                          @RequestParam("file") MultipartFile file,
                                          @RequestParam("altText") String altText,
                                          @RequestParam("sourceReference") String sourceReference,
                                          @RequestParam("rightsConfirmed") boolean rightsConfirmed) {
        return media.uploadReviewImage(Long.parseLong(jwt.getSubject()), productId, reviewId, file,
                altText, sourceReference, rightsConfirmed);
    }

    @PostMapping("/products/{productId}/reviews/{reviewId}/helpful")
    public ReviewHelpfulResponse markHelpful(@AuthenticationPrincipal Jwt jwt, @PathVariable Long productId,
                                             @PathVariable Long reviewId) {
        return reviews.markHelpful(Long.parseLong(jwt.getSubject()), productId, reviewId);
    }

    @DeleteMapping("/products/{productId}/reviews/{reviewId}/helpful")
    public ReviewHelpfulResponse removeHelpful(@AuthenticationPrincipal Jwt jwt, @PathVariable Long productId,
                                               @PathVariable Long reviewId) {
        return reviews.removeHelpful(Long.parseLong(jwt.getSubject()), productId, reviewId);
    }

    @PostMapping("/products/{productId}/reviews/{reviewId}/reports")
    public ReviewReportResponse report(@AuthenticationPrincipal Jwt jwt, @PathVariable Long productId,
                                       @PathVariable Long reviewId, @Valid @RequestBody ReviewReportRequest request) {
        return reviews.report(Long.parseLong(jwt.getSubject()), productId, reviewId, request);
    }

    @GetMapping("/admin/reviews/pending")
    public PageResponse<ReviewResponse> pending(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return reviews.pending(page, size);
    }

    @PostMapping("/admin/reviews/{reviewId}/{decision}")
    public ReviewResponse moderate(@PathVariable Long reviewId, @PathVariable String decision) {
        return reviews.moderate(reviewId, decision);
    }

    @GetMapping("/admin/review-reports/pending")
    public PageResponse<ReviewReportResponse> pendingReports(@RequestParam(defaultValue = "0") int page,
                                                             @RequestParam(defaultValue = "20") int size) {
        return reviews.pendingReports(page, size);
    }

    @PostMapping("/admin/review-reports/{reportId}/{decision}")
    public ReviewReportResponse moderateReport(@PathVariable Long reportId, @PathVariable String decision) {
        return reviews.moderateReport(reportId, decision);
    }
}
