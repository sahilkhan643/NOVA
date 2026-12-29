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
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "group_invites")
public class SocialGroupInvite {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private SocialGroup group;
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private UserAccount createdBy;
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Column(name = "accepted_at")
    private Instant acceptedAt;
    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected SocialGroupInvite() {}
    public SocialGroupInvite(SocialGroup group, String tokenHash, UserAccount createdBy, Instant expiresAt) { this.group = group; this.tokenHash = tokenHash; this.createdBy = createdBy; this.expiresAt = expiresAt; }
    public Long getId() { return id; }
    public SocialGroup getGroup() { return group; }
    public Instant getExpiresAt() { return expiresAt; }
    public boolean isUsableAt(Instant now) { return revokedAt == null && acceptedAt == null && expiresAt.isAfter(now); }
    public void accept(Instant now) { acceptedAt = now; }
    public boolean isAccepted() { return acceptedAt != null; }
    public boolean isRevoked() { return revokedAt != null; }
    public void revoke(Instant now) { revokedAt = now; }
}
