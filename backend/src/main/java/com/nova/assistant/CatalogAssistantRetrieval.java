package com.nova.assistant;

import com.nova.catalog.dto.ProductResponse;
import com.nova.catalog.service.CatalogService;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class CatalogAssistantRetrieval implements AssistantRetrieval {
    private static final Set<String> STOP = Set.of("the","and","for","with","under","below","from","show",
            "find","best","some","please","give","want","hai","hain","kya","mein","mujhe","dikhao",
            "chahiye","suggest","recommend","recommendations","products","ka","ki","ke","ko","do","rs","inr","compare","add","cart","budget","available");
    private final CatalogService catalog;
    public CatalogAssistantRetrieval(CatalogService catalog) { this.catalog = catalog; }

    public ProductResponse byId(Long id) { return catalog.getById(id); }

    @org.springframework.cache.annotation.Cacheable(cacheNames="catalog-products", keyGenerator="catalogSearchKeyGenerator")
    public List<ProductResponse> retrieve(String query, BigDecimal budget) {
        String normalized = query.toLowerCase(Locale.ROOT)
                .replace("doodh", "milk").replace("sabun", "soap").replace("shampoo", "shampoo")
                .replace("sasta", "budget").replace("saste", "budget");
        var matcher = Pattern.compile("[\\p{L}]{3,}").matcher(normalized);
        LinkedHashSet<String> terms = new LinkedHashSet<>();
        while (matcher.find() && terms.size() < 5) {
            String word = matcher.group();
            if (!STOP.contains(word) && !word.equals("products") && !word.equals("product")) terms.add(word);
        }
        if (terms.isEmpty() && budget != null) {
            return catalog.search("", "", "", "price-asc", 0, 48).content().stream()
                    .filter(p -> p.inStock() && "INR".equalsIgnoreCase(p.currency()) && p.price().compareTo(budget) <= 0)
                    .limit(6).toList();
        }
        Map<Long, ProductResponse> found = new LinkedHashMap<>();
        for (String term : terms) {
            for (var p : catalog.search(term, "", "", "relevance", 0, 24).content()) {
                if (p.active() && (budget == null || ("INR".equalsIgnoreCase(p.currency()) && p.price().compareTo(budget) <= 0)))
                    found.putIfAbsent(p.id(), p);
            }
        }
        return found.values().stream().sorted(Comparator
                .<ProductResponse>comparingLong(p -> -terms.stream().filter(t ->
                        (p.name() + " " + p.brand() + " " + p.category()).toLowerCase(Locale.ROOT).contains(t)).count())
                .thenComparing(p -> !p.inStock()).thenComparing(ProductResponse::price)).limit(6).toList();
    }
}
