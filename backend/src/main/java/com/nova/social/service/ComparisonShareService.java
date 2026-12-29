package com.nova.social.service;

import com.nova.auth.entity.UserAccount;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.catalog.dto.ProductResponse;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import com.nova.social.dto.ComparisonShareCreateRequest;
import com.nova.social.dto.ComparisonShareCreatedResponse;
import com.nova.social.dto.ComparisonSharedResponse;
import com.nova.social.dto.ComparisonShareLinkResponse;
import com.nova.social.entity.ComparisonShareLink;
import com.nova.social.repository.ComparisonShareLinkRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
@Transactional
public class ComparisonShareService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final ComparisonShareLinkRepository links;
    private final ProductRepository products;
    private final UserAccountRepository users;
    private final ObjectMapper mapper;

    public ComparisonShareService(ComparisonShareLinkRepository links, ProductRepository products,
                                  UserAccountRepository users, ObjectMapper mapper) {
        this.links = links;
        this.products = products;
        this.users = users;
        this.mapper = mapper;
    }

    public ComparisonShareCreatedResponse create(Long userId, ComparisonShareCreateRequest request) {
        if (request.productIds().stream().distinct().count() != request.productIds().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose distinct products for comparison");
        }
        Map<Long, Product> byId = products.findAllById(request.productIds()).stream()
                .filter(Product::isActive).collect(Collectors.toMap(Product::getId, product -> product));
        if (byId.size() != request.productIds().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Every shared product must still be active");
        }
        List<ProductResponse> snapshot = request.productIds().stream().map(byId::get)
                .map(ProductResponse::from).toList();
        String currency = snapshot.getFirst().currency();
        if (snapshot.stream().anyMatch(product -> !currency.equals(product.currency()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose products in the same currency");
        }
        UserAccount creator = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String json;
        try {
            json = mapper.writeValueAsString(snapshot);
        } catch (Exception error) {
            throw new IllegalStateException("Could not store the comparison snapshot", error);
        }
        Instant expiresAt = Instant.now().plus(request.expiresInDays(), ChronoUnit.DAYS);
        ComparisonShareLink link = links.save(new ComparisonShareLink(hash(rawToken), creator, json, expiresAt));
        return new ComparisonShareCreatedResponse(link.getId(), rawToken, expiresAt);
    }

    @Transactional(readOnly = true)
    public ComparisonSharedResponse get(String rawToken) {
        ComparisonShareLink link = findUsable(rawToken);
        try {
            ProductResponse[] snapshot = mapper.readValue(link.getSnapshotJson(), ProductResponse[].class);
            return new ComparisonSharedResponse(List.of(snapshot), link.getExpiresAt());
        } catch (Exception error) {
            throw new ResponseStatusException(HttpStatus.GONE, "This comparison link is unavailable");
        }
    }

    @Transactional(readOnly = true)
    public List<ComparisonShareLinkResponse> list(Long userId) {
        return links.findAllByCreator_IdAndRevokedAtIsNullOrderByCreatedAtDesc(userId).stream()
                .filter(link -> link.getExpiresAt().isAfter(Instant.now()))
                .map(ComparisonShareLinkResponse::from).toList();
    }

    public void revoke(Long userId, Long shareId) {
        ComparisonShareLink link = links.findById(shareId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comparison link not found"));
        if (!link.isOwnedBy(userId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Comparison link not found");
        link.revoke(Instant.now());
    }

    private ComparisonShareLink findUsable(String rawToken) {
        if (rawToken == null || rawToken.length() < 40 || rawToken.length() > 64) {
            throw new ResponseStatusException(HttpStatus.GONE, "This comparison link is unavailable");
        }
        return links.findByTokenHash(hash(rawToken)).filter(link -> link.isUsableAt(Instant.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.GONE, "This comparison link is unavailable"));
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
