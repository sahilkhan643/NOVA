package com.nova.ai.service;

import com.nova.ai.dto.ReviewInsightsRequest;
import com.nova.ai.dto.ReviewInsightsResponse;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import com.nova.reviews.repository.ReviewRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReviewIntelligenceClient {
    private final ProductRepository products;
    private final ReviewRepository reviews;
    private final RestClient client;

    public ReviewIntelligenceClient(ProductRepository products, ReviewRepository reviews, AiHttpClientFactory clients,
                                    @Value("${nova.ai.base-url}") String aiBaseUrl) {
        this.products = products; this.reviews = reviews; this.client = clients.create(aiBaseUrl);
    }

    @Transactional(readOnly = true)
    public ReviewInsightsResponse insights(Long productId) {
        Product product = products.findById(productId).filter(Product::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        List<ReviewInsightsRequest.ApprovedReview> approved = reviews
                .findTop100ByProduct_IdAndStatusOrderByCreatedAtDesc(productId, "APPROVED").stream()
                .map(review -> new ReviewInsightsRequest.ApprovedReview(review.getId(), review.getRating(), review.getTitle(), review.getBody()))
                .toList();
        try {
            return client.post().uri("/api/v1/review-intelligence/insights")
                    .body(new ReviewInsightsRequest(product.getName(), approved))
                    .retrieve().body(ReviewInsightsResponse.class);
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Review insights are temporarily unavailable", error);
        }
    }
}
