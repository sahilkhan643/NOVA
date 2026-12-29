package com.nova.price.service;

import com.nova.auth.repository.UserAccountRepository;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import com.nova.price.dto.NotificationResponse;
import com.nova.price.dto.PriceAlertCreateRequest;
import com.nova.price.dto.PriceAlertResponse;
import com.nova.price.dto.PriceAlertUpdateRequest;
import com.nova.price.dto.PriceHistoryResponse;
import com.nova.price.dto.PriceObservationRequest;
import com.nova.price.entity.PriceAlert;
import com.nova.price.entity.PriceObservation;
import com.nova.price.entity.UserNotification;
import com.nova.price.repository.NotificationRepository;
import com.nova.price.repository.PriceAlertRepository;
import com.nova.price.repository.PriceObservationRepository;
import com.nova.notifications.service.NotificationService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class PriceTrackingService {
    private final PriceObservationRepository observations;
    private final PriceAlertRepository alerts;
    private final NotificationService notifications;
    private final ProductRepository products;
    private final UserAccountRepository users;

    public PriceTrackingService(PriceObservationRepository observations, PriceAlertRepository alerts,
                                NotificationService notifications, ProductRepository products,
                                UserAccountRepository users) {
        this.observations = observations; this.alerts = alerts; this.notifications = notifications;
        this.products = products; this.users = users;
    }

    @Transactional(readOnly = true)
    public List<PriceHistoryResponse> history(Long productId) {
        requireProduct(productId);
        return observations.findTop100ByProduct_IdOrderByObservedAtDesc(productId).stream()
                .map(PriceHistoryResponse::from).toList();
    }

    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "admin-dashboard"}, allEntries = true)
    public PriceHistoryResponse observe(Long productId, PriceObservationRequest request) {
        Product product = products.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        String currency = request.currency().toUpperCase(Locale.ROOT);
        if (!currency.equals(product.getCurrency())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Observed price currency must match the product currency");
        }
        PriceObservation observation = observations.save(new PriceObservation(product, request.price(), currency, request.source()));
        product.setPrice(request.price());
        for (PriceAlert alert : alerts.findByProduct_IdAndActiveTrueAndCurrency(productId, currency)) {
            if (request.price().compareTo(alert.getTargetPrice()) <= 0) {
                alert.trigger();
                String title = "Price target reached";
                String body = product.getName() + " was observed at " + currency + " " + request.price()
                        + " (source: " + request.source() + ").";
                notifications.publish(alert.getUser(), "PRICE_ALERT", title, body);
            }
        }
        return PriceHistoryResponse.from(observation);
    }

    public PriceAlertResponse createAlert(Long userId, PriceAlertCreateRequest request) {
        Product product = requireProduct(request.productId());
        String currency = request.currency().toUpperCase(Locale.ROOT);
        if (!currency.equals(product.getCurrency())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Alert currency must match the product currency");
        }
        var user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
        return PriceAlertResponse.from(alerts.save(new PriceAlert(user, product, request.targetPrice(), currency)));
    }

    @Transactional(readOnly = true)
    public List<PriceAlertResponse> listAlerts(Long userId) {
        return alerts.findAllByUser_IdOrderByCreatedAtDesc(userId).stream().map(PriceAlertResponse::from).toList();
    }

    public PriceAlertResponse updateAlert(Long userId, Long alertId, PriceAlertUpdateRequest request) {
        PriceAlert alert = alerts.findByIdAndUser_Id(alertId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Price alert not found"));
        BigDecimal target = request.targetPrice() == null ? alert.getTargetPrice() : request.targetPrice();
        boolean active = request.active() == null ? alert.isActive() : request.active();
        alert.update(target, active);
        return PriceAlertResponse.from(alert);
    }

    public void deleteAlert(Long userId, Long alertId) {
        PriceAlert alert = alerts.findByIdAndUser_Id(alertId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Price alert not found"));
        alerts.delete(alert);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listNotifications(Long userId) {
        return notifications.list(userId);
    }

    public NotificationResponse readNotification(Long userId, Long notificationId) {
        return notifications.read(userId, notificationId);
    }

    public int readAllNotifications(Long userId) {
        return notifications.readAll(userId);
    }

    private Product requireProduct(Long productId) {
        return products.findById(productId).filter(Product::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }
}
