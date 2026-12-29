package com.nova.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
public class UserAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Column(nullable = false, length = 24)
    private String status = "ACTIVE";

    @Column(name = "token_version", nullable = false)
    private long tokenVersion;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = true;

    @Column(name = "referral_code", nullable = false, unique = true, length = 24)
    private String referralCode;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "last_logout_at")
    private Instant lastLogoutAt;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    protected UserAccount() {}

    public UserAccount(String email, String passwordHash, String displayName, Role customerRole) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.referralCode = "NOVA-" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase(java.util.Locale.ROOT);
        this.roles.add(customerRole);
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getDisplayName() { return displayName; }
    public String getStatus() { return status; }
    public long getTokenVersion() { return tokenVersion; }
    public boolean isEmailVerified() { return emailVerified; }
    public String getReferralCode() { return referralCode; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastLoginAt() { return lastLoginAt; }
    public Instant getLastLogoutAt() { return lastLogoutAt; }
    public Set<Role> getRoles() { return roles; }
    public void setDisplayName(String displayName) { this.displayName = displayName.strip(); }
    public void setStatus(String status) { this.status = status; }
    public void invalidateSessions() { tokenVersion++; }
    public void requireEmailVerification() { this.emailVerified = false; }
    public void verifyEmail() { this.emailVerified = true; }
    public void recordSuccessfulLogin(Instant at) { this.lastLoginAt = at; }
    public void recordLogout(Instant at) { this.lastLogoutAt = at; }
    public void changePassword(String passwordHash) { this.passwordHash = passwordHash; invalidateSessions(); }
}
