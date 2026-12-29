package com.nova.social.entity;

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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "shared_products", uniqueConstraints = @UniqueConstraint(name = "uq_group_shared_product", columnNames = {"group_id", "product_id"}))
public class SharedProduct {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private SocialGroup group;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shared_by_user_id", nullable = false)
    private UserAccount sharedBy;
    @Column(length = 1000)
    private String note;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected SharedProduct() {}
    public SharedProduct(SocialGroup group, Product product, UserAccount sharedBy, String note) { this.group = group; this.product = product; this.sharedBy = sharedBy; this.note = note; this.createdAt = Instant.now(); }
    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public UserAccount getSharedBy() { return sharedBy; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }
}
