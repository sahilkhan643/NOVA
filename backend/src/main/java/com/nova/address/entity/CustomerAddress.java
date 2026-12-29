package com.nova.address.entity;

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
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "addresses")
public class CustomerAddress {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount user;
    @Column(name = "recipient_name", nullable = false, length = 120)
    private String recipientName;
    @Column(nullable = false, length = 220)
    private String line1;
    @Column(length = 220)
    private String line2;
    @Column(nullable = false, length = 120)
    private String city;
    @Column(nullable = false, length = 120)
    private String region;
    @Column(name = "postal_code", nullable = false, length = 20)
    private String postalCode;
    @Column(nullable = false, length = 2)
    private String country;
    @Column(name = "is_default", nullable = false)
    private boolean defaultAddress;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CustomerAddress() {}
    public CustomerAddress(UserAccount user, String recipientName, String line1, String line2, String city,
                           String region, String postalCode, String country, boolean isDefault) {
        this.user = user; update(recipientName, line1, line2, city, region, postalCode, country, isDefault);
    }
    @PrePersist void beforeInsert() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate void beforeUpdate() { updatedAt = Instant.now(); }
    public Long getId() { return id; }
    public UserAccount getUser() { return user; }
    public String getRecipientName() { return recipientName; }
    public String getLine1() { return line1; }
    public String getLine2() { return line2; }
    public String getCity() { return city; }
    public String getRegion() { return region; }
    public String getPostalCode() { return postalCode; }
    public String getCountry() { return country; }
    public boolean isDefault() { return defaultAddress; }
    public void setDefault(boolean value) { defaultAddress = value; }
    public void update(String recipientName, String line1, String line2, String city, String region,
                       String postalCode, String country, boolean isDefault) {
        this.recipientName = recipientName.strip(); this.line1 = line1.strip();
        this.line2 = line2 == null || line2.isBlank() ? null : line2.strip(); this.city = city.strip();
        this.region = region.strip(); this.postalCode = postalCode.strip(); this.country = country.strip().toUpperCase();
        this.defaultAddress = isDefault;
    }
}
