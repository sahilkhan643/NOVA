package com.nova.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "user_profiles")
public class UserProfile {
    @Id
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id")
    private UserAccount user;

    @Column(length = 40)
    private String phone;

    @Column(nullable = false, length = 20)
    private String locale = "en-IN";

    @Column(name = "preferences", nullable = false, columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> preferences = new HashMap<>();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserProfile() {}
    public UserProfile(UserAccount user) { this.user = user; this.updatedAt = Instant.now(); }
    @PreUpdate void beforeUpdate() { updatedAt = Instant.now(); }
    public Long getUserId() { return userId; }
    public UserAccount getUser() { return user; }
    public String getPhone() { return phone; }
    public String getLocale() { return locale; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Map<String, Object> getPreferences() { return preferences; }
    public List<String> getShoppingInterests() {
        Object value = preferences.get("shoppingInterests");
        if (!(value instanceof List<?> items)) return List.of();
        return items.stream().filter(String.class::isInstance).map(String.class::cast).toList();
    }
    public void update(String phone, String locale, List<String> shoppingInterests) {
        this.phone = phone == null || phone.isBlank() ? null : phone.strip();
        this.locale = locale.strip();
        if (shoppingInterests == null || shoppingInterests.isEmpty()) preferences.remove("shoppingInterests");
        else preferences.put("shoppingInterests", List.copyOf(shoppingInterests));
    }
}
