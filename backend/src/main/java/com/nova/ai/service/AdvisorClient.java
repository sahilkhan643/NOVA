package com.nova.ai.service;

import com.nova.ai.dto.AdvisorCandidate;
import com.nova.ai.dto.AdvisorRequest;
import com.nova.ai.dto.AdvisorResponse;
import com.nova.catalog.dto.ProductResponse;
import com.nova.catalog.service.CatalogService;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class AdvisorClient {
    private final CatalogService catalog;
    private final RestClient client;

    public AdvisorClient(CatalogService catalog, AiHttpClientFactory clients,
                         @Value("${nova.ai.base-url}") String aiBaseUrl) {
        this.catalog = catalog;
        this.client = clients.create(aiBaseUrl);
    }

    public AdvisorResponse recommend(AdvisorRequest request) {
        List<AdvisorCandidate> candidates = catalog.advisorCandidates().stream()
                .filter(p -> request.budgetAmount() == null || !p.currency().equalsIgnoreCase(currency(request))
                        || p.price().compareTo(request.budgetAmount()) <= 0)
                .map(this::candidate).toList();
        if (candidates.isEmpty()) {
            return new AdvisorResponse("No catalogue items match the supplied budget and currency.", "nova-deterministic-advisor-v0.1", List.of(),
                    List.of("The demo catalogue may not contain an item for this request."));
        }
        InternalAdvisorRequest internal = new InternalAdvisorRequest(
                request.query(), request.budgetAmount(), currency(request),
                request.preferences() == null ? List.of() : request.preferences(),
                request.limit() == null ? 5 : request.limit(), candidates);
        try {
            AdvisorResponse result = client.post().uri("/api/v1/advisor/recommendations")
                    .body(internal).retrieve().body(AdvisorResponse.class);
            if (valid(result, candidates, internal.limit())) return result;
        } catch (RestClientException | IllegalArgumentException unavailable) {
            // Use catalogue facts when the advisor service is unavailable.
        }
        return fallback(request, candidates, internal.limit());
    }

    private boolean valid(AdvisorResponse response, List<AdvisorCandidate> candidates, int limit) {
        if (response == null || response.summary() == null || response.summary().length() > 1000
                || response.modelVersion() == null || response.limitations() == null
                || response.recommendations() == null || response.recommendations().size() > limit) return false;
        Set<Long> seen = new HashSet<>();
        return response.recommendations().stream().allMatch(item -> item != null && seen.add(item.productId())
                && candidates.stream().anyMatch(candidate -> candidate.id().equals(item.productId())
                        && candidate.slug().equals(item.slug()))
                && item.reason() != null && item.reason().length() <= 500);
    }

    private AdvisorResponse fallback(AdvisorRequest request, List<AdvisorCandidate> candidates, int limit) {
        Set<String> terms = words(request.query() + " " + (request.preferences() == null
                ? "" : String.join(" ", request.preferences())));
        List<AdvisorResponse.Recommendation> results = new java.util.ArrayList<>();
        candidates.stream().sorted(Comparator
                .<AdvisorCandidate>comparingInt(c -> overlap(c, terms)).reversed()
                .thenComparing(AdvisorCandidate::price).thenComparing(AdvisorCandidate::name))
                .limit(limit).forEach(candidate -> results.add(new AdvisorResponse.Recommendation(
                        candidate.id(), candidate.slug(), results.size() + 1,
                        "This item is available in the catalogue. Review its listed details and price.",
                        List.of(), List.of(), List.of(candidate.name()), "LOW")));
        return new AdvisorResponse("Catalogue suggestions using listed information.",
                "nova-deterministic-advisor-v0.1", results,
                List.of("The advisor service was unavailable. Suggestions use catalogue wording and price only."));
    }

    private int overlap(AdvisorCandidate candidate, Set<String> terms) {
        Set<String> words = words(candidate.name() + " " + candidate.brand() + " " + candidate.category()
                + " " + candidate.description() + " " + candidate.featureSummary());
        words.retainAll(terms);
        return words.size();
    }

    private Set<String> words(String input) {
        Set<String> result = new HashSet<>();
        var matcher = Pattern.compile("[a-z0-9]{3,}").matcher(input.toLowerCase(Locale.ROOT));
        while (matcher.find()) result.add(matcher.group());
        return result;
    }

    private AdvisorCandidate candidate(ProductResponse p) {
        return new AdvisorCandidate(p.id(), p.slug(), p.name(), p.brand(), p.category(),
                p.description(), p.featureSummary(), p.price(), p.currency());
    }

    private String currency(AdvisorRequest request) {
        return request.currency() == null || request.currency().isBlank()
                ? "INR" : request.currency().toUpperCase(Locale.ROOT);
    }

    private record InternalAdvisorRequest(String query, java.math.BigDecimal budgetAmount, String currency,
                                          List<String> preferences, int limit, List<AdvisorCandidate> candidates) {}
}
