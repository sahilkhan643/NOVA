package com.nova.price.entity;

import com.nova.catalog.entity.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "product_price_history")
public class PriceObservation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;
    @Column(nullable = false, length = 3)
    private String currency;
    @Column(nullable = false, length = 200)
    private String source;
    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    protected PriceObservation() {}
    public PriceObservation(Product product, BigDecimal price, String currency, String source) {
        this.product = product; this.price = price; this.currency = currency; this.source = source.strip();
        this.observedAt = Instant.now();
    }
    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public BigDecimal getPrice() { return price; }
    public String getCurrency() { return currency; }
    public String getSource() { return source; }
    public Instant getObservedAt() { return observedAt; }
}
