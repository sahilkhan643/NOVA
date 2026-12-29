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
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(name = "group_members", uniqueConstraints = @UniqueConstraint(name = "uq_group_member", columnNames = {"group_id", "user_id"}))
public class SocialGroupMember {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private SocialGroup group;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount user;
    @Column(nullable = false, length = 16)
    private String role;
    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;
    @Column(name = "notification_preference", nullable = false)
    private boolean notificationPreference = true;

    protected SocialGroupMember() {}
    public SocialGroupMember(SocialGroup group, UserAccount user, String role) { this.group = group; this.user = user; this.role = role; this.joinedAt = Instant.now(); }
    public Long getId() { return id; }
    public SocialGroup getGroup() { return group; }
    public UserAccount getUser() { return user; }
    public String getRole() { return role; }
    public Instant getJoinedAt() { return joinedAt; }
    public boolean isNotificationPreference() { return notificationPreference; }
    public void setNotificationPreference(boolean enabled) { this.notificationPreference = enabled; }
}
