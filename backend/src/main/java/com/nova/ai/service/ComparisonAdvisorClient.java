package com.nova.ai.service;

import com.nova.ai.dto.AdvisorCandidate;
import com.nova.ai.dto.ComparisonVerdictRequest;
import com.nova.ai.dto.ComparisonVerdictResponse;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ComparisonAdvisorClient {
    private static final Pattern WORDS = Pattern.compile("[a-z0-9]{3,}");
    private final ProductRepository products;
    private final RestClient client;

    public ComparisonAdvisorClient(ProductRepository products, AiHttpClientFactory clients,
                                   @Value("${nova.ai.base-url}") String aiBaseUrl) {
        this.products = products;
        this.client = clients.create(aiBaseUrl);
    }

    public ComparisonVerdictResponse compare(ComparisonVerdictRequest request) {
        if (request.productIds().stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(request.productIds()).size() != request.productIds().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose two to four different catalogue products");
        }
        Map<Long, Product> byId = products.findAllById(request.productIds()).stream()
                .filter(Product::isActive).collect(Collectors.toMap(Product::getId, product -> product));
        if (byId.size() != request.productIds().size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "One or more comparison products are unavailable");
        }
        List<Product> ordered = request.productIds().stream().map(byId::get).toList();
        String currency = ordered.get(0).getCurrency();
        if (ordered.stream().anyMatch(product -> !product.getCurrency().equalsIgnoreCase(currency))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Compare products that use the same currency");
        }
        List<AdvisorCandidate> candidates = ordered.stream().map(product -> new AdvisorCandidate(
                product.getId(), product.getSlug(), product.getName(), product.getBrand(), product.getCategorySlug(),
                product.getDescription(), product.getFeatureSummary(), product.getPrice(), product.getCurrency())).toList();
        try {
            ComparisonVerdictResponse response = client.post().uri("/api/v1/comparison/verdict")
                    .body(new InternalRequest(request.priorities().strip(), candidates))
                    .retrieve().body(ComparisonVerdictResponse.class);
            if (valid(response, byId.keySet())) return response;
        } catch (RestClientException | IllegalArgumentException ignored) {
            // Return a grounded local comparison if the AI service or provider is unavailable.
        }
        return deterministic(request.priorities(), ordered);
    }

    private boolean valid(ComparisonVerdictResponse response, Set<Long> candidateIds) {
        return response != null && response.summary() != null && response.summary().length() <= 500
                && (response.recommendedProductId() == null || candidateIds.contains(response.recommendedProductId()))
                && response.reason() != null && response.reason().length() <= 500
                && response.modelVersion() != null && response.limitations() != null;
    }

    private ComparisonVerdictResponse deterministic(String priorities, List<Product> candidates) {
        Set<String> terms = words(priorities);
        List<Product> ranked = new ArrayList<>(candidates);
        ranked.sort((left, right) -> {
            int overlap = Integer.compare(overlap(right, terms), overlap(left, terms));
            if (overlap != 0) return overlap;
            int price = left.getPrice().compareTo(right.getPrice());
            return price != 0 ? price : left.getName().compareToIgnoreCase(right.getName());
        });
        Product first = ranked.get(0);
        Long recommendedId = overlap(first, terms) == 0 ? null : first.getId();
        String summary = recommendedId == null
                ? "The listed catalogue facts do not show a clear match for those priorities. Compare the prices and features shown above."
                : "This product's listed catalogue wording overlaps most with your stated priorities; review the displayed price and features before choosing.";
        String reason = recommendedId == null ? "No listed feature or description matched the priority wording."
                : "The name, category, description or listed features overlap with some of your priority words.";
        return new ComparisonVerdictResponse(summary, recommendedId, reason, "nova-deterministic-comparison-v0.1",
                List.of("This comparison uses only catalogue wording and listed prices; it does not verify real-world performance.",
                        "Ratings and review counts are supplied by the catalogue and may be unavailable for demo items."));
    }

    private int overlap(Product product, Set<String> terms) {
        Set<String> productTerms = words(product.getName() + " " + product.getBrand() + " " + product.getCategorySlug()
                + " " + product.getDescription() + " " + (product.getFeatureSummary() == null ? "" : product.getFeatureSummary()));
        productTerms.retainAll(terms);
        return productTerms.size();
    }

    private Set<String> words(String value) {
        var matcher = WORDS.matcher(value.toLowerCase(Locale.ROOT));
        Set<String> words = new HashSet<>();
        while (matcher.find()) words.add(matcher.group());
        return words;
    }

    private record InternalRequest(String priorities, List<AdvisorCandidate> candidates) {}
}
