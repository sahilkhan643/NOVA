package com.nova.recommendations.service;

import com.nova.auth.repository.UserProfileRepository;
import com.nova.catalog.dto.ProductResponse;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import com.nova.recommendations.dto.RecommendationResponse;
import com.nova.wishlist.repository.WishlistRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecommendationService {
    private final ProductRepository products;
    private final UserProfileRepository profiles;
    private final WishlistRepository wishlist;

    public RecommendationService(ProductRepository products, UserProfileRepository profiles, WishlistRepository wishlist) {
        this.products = products;
        this.profiles = profiles;
        this.wishlist = wishlist;
    }

    @Transactional(readOnly = true)
    public RecommendationResponse forCustomer(Long userId) {
        List<String> declared = profiles.findByUser_Id(userId).map(profile -> profile.getShoppingInterests()).orElse(List.of());
        List<Product> saved = wishlist.findByUser_IdOrderByCreatedAtDesc(userId).stream()
                .map(item -> item.getProduct()).filter(Product::isActive).toList();
        Map<String, Integer> categoryScores = new HashMap<>();
        for (int index = 0; index < declared.size(); index++) categoryScores.put(declared.get(index), 100 - index * 10);
        for (Product product : saved) categoryScores.merge(product.getCategorySlug(), 5, Integer::sum);

        Set<Long> savedIds = new HashSet<>();
        saved.forEach(product -> savedIds.add(product.getId()));
        List<Product> available = products.findTop50ByActiveTrueOrderByNameAsc().stream()
                .filter(product -> product.getStockQuantity() > 0).toList();
        List<Product> newOptions = available.stream().filter(product -> !savedIds.contains(product.getId())).toList();
        if (!newOptions.isEmpty()) available = newOptions;
        available = new ArrayList<>(available);
        available.sort(Comparator.<Product>comparingInt(product -> categoryScores.getOrDefault(product.getCategorySlug(), 0))
                .reversed().thenComparing(Product::getId));
        List<String> signals = new ArrayList<>(categoryScores.keySet());
        signals.sort(Comparator.comparingInt((String category) -> categoryScores.get(category)).reversed().thenComparing(String::compareTo));
        boolean personalized = !signals.isEmpty();
        String reason = !declared.isEmpty()
                ? "Ranked using your selected shopping interests."
                : personalized ? "Ranked using the categories represented in your saved products."
                : "New shopper suggestions from the available catalogue. Choose interests in Profile to personalize this list.";
        return new RecommendationResponse(available.stream().limit(8).map(ProductResponse::from).toList(), personalized, signals, reason);
    }
}
