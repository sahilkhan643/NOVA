package com.nova.rewards.entity;

import com.nova.auth.entity.UserAccount;
import com.nova.orders.entity.CustomerOrder;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "reward_ledger", uniqueConstraints =
        @UniqueConstraint(name = "uq_reward_order_event", columnNames = {"order_id", "event_type"}))
public class RewardLedgerEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private CustomerOrder order;

    @Column(name = "event_type", nullable = false, length = 32)
    private String eventType;

    @Column(name = "points_delta", nullable = false)
    private int pointsDelta;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RewardLedgerEntry() {}

    public RewardLedgerEntry(UserAccount user, CustomerOrder order, String eventType, int pointsDelta) {
        this.user = user;
        this.order = order;
        this.eventType = eventType;
        this.pointsDelta = pointsDelta;
    }

    @PrePersist void beforeInsert() { createdAt = Instant.now(); }
    public Long getId() { return id; }
    public UserAccount getUser() { return user; }
    public CustomerOrder getOrder() { return order; }
    public String getEventType() { return eventType; }
    public int getPointsDelta() { return pointsDelta; }
    public Instant getCreatedAt() { return createdAt; }
}
