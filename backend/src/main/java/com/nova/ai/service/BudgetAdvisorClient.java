package com.nova.ai.service;

import com.nova.ai.dto.AdvisorCandidate;
import com.nova.ai.dto.BudgetAdvisorRequest;
import com.nova.ai.dto.BudgetAdvisorResponse;
import com.nova.catalog.entity.Product;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class BudgetAdvisorClient {
    private static final Pattern WORDS = Pattern.compile("[a-z0-9]{3,}");
    private final RestClient client;

    public BudgetAdvisorClient(AiHttpClientFactory clients, @Value("${nova.ai.base-url}") String aiBaseUrl) {
        this.client = clients.create(aiBaseUrl);
    }

    public BudgetAdvisorResponse suggest(BigDecimal availableAmount, String currency, String priorities,
                                         List<Product> products) {
        List<AdvisorCandidate> candidates = products.stream().map(product -> new AdvisorCandidate(
                product.getId(), product.getSlug(), product.getName(), product.getBrand(), product.getCategorySlug(),
                product.getDescription(), product.getFeatureSummary(), product.getPrice(), product.getCurrency())).toList();
        if (candidates.isEmpty()) {
            return new BudgetAdvisorResponse("No in-stock catalogue item fits the current remaining amount.",
                    "nova-deterministic-budget-v0.1", List.of(),
                    List.of("Each option is considered individually; options are not a combined basket."));
        }
        Map<Long, Product> byId = products.stream().collect(Collectors.toMap(Product::getId, product -> product));
        try {
            BudgetAdvisorResponse generated = client.post().uri("/api/v1/budget/suggestions")
                    .body(new BudgetAdvisorRequest(availableAmount, currency, priorities, 5, candidates))
                    .retrieve().body(BudgetAdvisorResponse.class);
            if (valid(generated, byId, availableAmount)) return generated;
        } catch (RestClientException | IllegalArgumentException ignored) {
            // Provider and service failures use the same grounded local ranking below.
        }
        Set<String> terms = words(priorities);
        List<BudgetAdvisorResponse.Option> options = products.stream()
                .sorted((left, right) -> {
                    int score = Integer.compare(overlap(right, terms), overlap(left, terms));
                    if (score != 0) return score;
                    int price = left.getPrice().compareTo(right.getPrice());
                    return price != 0 ? price : left.getName().compareToIgnoreCase(right.getName());
                })
                .limit(5)
                .map(product -> new BudgetAdvisorResponse.Option(product.getId(),
                        overlap(product, terms) > 0
                                ? "Catalogue wording matches part of your stated priorities."
                                : "This in-stock catalogue item fits the current remaining amount."))
                .toList();
        return new BudgetAdvisorResponse("These individual catalogue options fit your remaining amount.",
                "nova-deterministic-budget-v0.1", options,
                List.of("Each option is considered individually; adding several options may exceed the budget.",
                        "Prices are current demo catalogue values and exclude taxes, shipping and discounts."));
    }

    private boolean valid(BudgetAdvisorResponse response, Map<Long, Product> products, BigDecimal available) {
        if (response == null || response.options() == null || response.options().size() > 5) return false;
        Set<Long> seen = new java.util.HashSet<>();
        for (BudgetAdvisorResponse.Option option : response.options()) {
            Product product = option == null ? null : products.get(option.productId());
            if (product == null || !seen.add(product.getId()) || option.reason() == null
                    || option.reason().isBlank() || option.reason().length() > 300
                    || product.getPrice().compareTo(available) > 0) return false;
        }
        return response.summary() != null && response.summary().length() <= 500
                && response.modelVersion() != null && response.limitations() != null;
    }

    private Set<String> words(String value) {
        if (value == null || value.isBlank()) return Set.of();
        var matcher = WORDS.matcher(value.toLowerCase(Locale.ROOT));
        java.util.HashSet<String> result = new java.util.HashSet<>();
        while (matcher.find()) result.add(matcher.group());
        return result;
    }

    private int overlap(Product product, Set<String> terms) {
        Set<String> productTerms = words(product.getName() + " " + product.getBrand() + " " + product.getCategorySlug()
                + " " + product.getDescription() + " " + (product.getFeatureSummary() == null ? "" : product.getFeatureSummary()));
        productTerms.retainAll(terms);
        return productTerms.size();
    }
}
