package com.nova.social.entity;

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
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "social_user_blocks", uniqueConstraints =
        @UniqueConstraint(name = "uq_social_user_block", columnNames = {"blocker_user_id", "blocked_user_id"}))
public class SocialUserBlock {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blocker_user_id", nullable = false)
    private UserAccount blocker;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blocked_user_id", nullable = false)
    private UserAccount blocked;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected SocialUserBlock() {}

    public SocialUserBlock(UserAccount blocker, UserAccount blocked) {
        this.blocker = blocker;
        this.blocked = blocked;
    }

    @PrePersist void beforeInsert() { createdAt = Instant.now(); }
    public Long getId() { return id; }
    public UserAccount getBlocked() { return blocked; }
}
