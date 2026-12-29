package com.nova.rewards.entity;

import com.nova.auth.entity.UserAccount;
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
import java.time.Instant;

@Entity
@Table(name = "referrals")
public class Referral {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "referrer_user_id", nullable = false)
    private UserAccount referrer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "referred_user_id", nullable = false, unique = true)
    private UserAccount referred;

    @Column(nullable = false, length = 16)
    private String status = "PENDING";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "qualified_at")
    private Instant qualifiedAt;

    protected Referral() {}

    public Referral(UserAccount referrer, UserAccount referred) {
        this.referrer = referrer;
        this.referred = referred;
    }

    @PrePersist void beforeInsert() { createdAt = Instant.now(); }
    public Long getId() { return id; }
    public UserAccount getReferrer() { return referrer; }
    public UserAccount getReferred() { return referred; }
    public String getStatus() { return status; }
    public void qualify(Instant now) { status = "QUALIFIED"; qualifiedAt = now; }
}
