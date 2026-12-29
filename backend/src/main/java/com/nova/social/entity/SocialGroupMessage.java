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
import java.time.Instant;

@Entity
@Table(name = "group_messages")
public class SocialGroupMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private SocialGroup group;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_user_id", nullable = false)
    private UserAccount sender;
    @Column(nullable = false, length = 2000)
    private String message;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected SocialGroupMessage() {}
    public SocialGroupMessage(SocialGroup group, UserAccount sender, String message, Product product) { this.group = group; this.sender = sender; this.message = message; this.product = product; this.createdAt = Instant.now(); }
    public Long getId() { return id; }
    public UserAccount getSender() { return sender; }
    public String getMessage() { return message; }
    public Product getProduct() { return product; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDeletedAt() { return deletedAt; }
    public void remove(Instant now) { deletedAt = now; }
}
