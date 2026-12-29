package com.nova.catalog.service;

import com.nova.auth.repository.UserAccountRepository;
import com.nova.catalog.dto.AdminDashboardSummaryResponse;
import com.nova.catalog.repository.ProductRepository;
import com.nova.images.repository.MediaAssetRepository;
import com.nova.orders.repository.OrderRepository;
import com.nova.reviews.repository.ReviewRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminDashboardService {
    private final ProductRepository products;
    private final UserAccountRepository users;
    private final OrderRepository orders;
    private final ReviewRepository reviews;
    private final MediaAssetRepository media;

    public AdminDashboardService(ProductRepository products, UserAccountRepository users,
                                 OrderRepository orders, ReviewRepository reviews,
                                 MediaAssetRepository media) {
        this.products = products;
        this.users = users;
        this.orders = orders;
        this.reviews = reviews;
        this.media = media;
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "admin-dashboard", key = "'summary'")
    public AdminDashboardSummaryResponse summary() {
        return new AdminDashboardSummaryResponse(products.countByActiveTrue(), products.count(),
                users.countByStatus("ACTIVE"), users.count(), orders.countByStatus("PLACED"),
                reviews.countByStatus("PENDING"), media.countByModerationStatus("PENDING"));
    }
}
