package com.nova.price.entity;

import com.nova.auth.entity.UserAccount;
import com.nova.catalog.entity.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "price_alerts")
public class PriceAlert {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount user;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @Column(name = "target_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal targetPrice;
    @Column(nullable = false, length = 3)
    private String currency;
    @Column(nullable = false)
    private boolean active = true;
    @Column(name = "triggered_at")
    private Instant triggeredAt;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PriceAlert() {}
    public PriceAlert(UserAccount user, Product product, BigDecimal targetPrice, String currency) {
        this.user = user; this.product = product; this.targetPrice = targetPrice; this.currency = currency;
    }
    @PrePersist void beforeInsert() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate void beforeUpdate() { updatedAt = Instant.now(); }
    public Long getId() { return id; }
    public UserAccount getUser() { return user; }
    public Product getProduct() { return product; }
    public BigDecimal getTargetPrice() { return targetPrice; }
    public String getCurrency() { return currency; }
    public boolean isActive() { return active; }
    public Instant getTriggeredAt() { return triggeredAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void update(BigDecimal targetPrice, boolean active) {
        this.targetPrice = targetPrice;
        this.active = active;
        this.triggeredAt = null;
    }
    public void trigger() { this.active = false; this.triggeredAt = Instant.now(); }
}
