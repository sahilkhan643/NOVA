package com.nova.orders.entity;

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

@Entity
@Table(name = "order_items")
public class OrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrder order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "product_snapshot", nullable = false, columnDefinition = "text")
    private String productSnapshot;

    @Column(name = "product_name", nullable = false, length = 180)
    private String productName;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "line_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;

    protected OrderItem() {}

    public OrderItem(Product product, String productSnapshot, String productName, int quantity,
                     BigDecimal unitPrice, BigDecimal lineTotal) {
        this.product = product; this.productSnapshot = productSnapshot; this.productName = productName;
        this.quantity = quantity; this.unitPrice = unitPrice; this.lineTotal = lineTotal;
    }

    public void setOrder(CustomerOrder order) { this.order = order; }
    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public String getProductSnapshot() { return productSnapshot; }
    public String getProductName() { return productName; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getLineTotal() { return lineTotal; }
}
