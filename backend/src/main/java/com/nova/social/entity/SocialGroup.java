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
@Table(name = "social_groups")
public class SocialGroup {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_user_id", nullable = false)
    private UserAccount owner;
    @Column(nullable = false, length = 100)
    private String name;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "archived_at")
    private Instant archivedAt;

    protected SocialGroup() {}
    public SocialGroup(UserAccount owner, String name) { this.owner = owner; this.name = name; this.createdAt = Instant.now(); }
    public Long getId() { return id; }
    public UserAccount getOwner() { return owner; }
    public String getName() { return name; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isArchived() { return archivedAt != null; }
}
