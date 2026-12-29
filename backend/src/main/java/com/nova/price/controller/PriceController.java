package com.nova.price.controller;

import com.nova.price.dto.PriceAlertCreateRequest;
import com.nova.price.dto.PriceAlertResponse;
import com.nova.price.dto.PriceAlertUpdateRequest;
import com.nova.price.dto.PriceHistoryResponse;
import com.nova.price.dto.PriceObservationRequest;
import com.nova.price.service.PriceTrackingService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PriceController {
    private final PriceTrackingService prices;
    public PriceController(PriceTrackingService prices) { this.prices = prices; }

    @GetMapping("/products/{productId}/price-history")
    public List<PriceHistoryResponse> history(@PathVariable Long productId) { return prices.history(productId); }

    @PostMapping("/admin/products/{productId}/price-observations")
    public PriceHistoryResponse observe(@PathVariable Long productId, @Valid @RequestBody PriceObservationRequest request) {
        return prices.observe(productId, request);
    }

    @PostMapping("/price-alerts")
    @ResponseStatus(HttpStatus.CREATED)
    public PriceAlertResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PriceAlertCreateRequest request) {
        return prices.createAlert(userId(jwt), request);
    }

    @GetMapping("/price-alerts")
    public List<PriceAlertResponse> alerts(@AuthenticationPrincipal Jwt jwt) { return prices.listAlerts(userId(jwt)); }

    @PatchMapping("/price-alerts/{alertId}")
    public PriceAlertResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long alertId,
                                     @Valid @RequestBody PriceAlertUpdateRequest request) {
        return prices.updateAlert(userId(jwt), alertId, request);
    }

    @DeleteMapping("/price-alerts/{alertId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long alertId) {
        prices.deleteAlert(userId(jwt), alertId);
    }

    private long userId(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
}
