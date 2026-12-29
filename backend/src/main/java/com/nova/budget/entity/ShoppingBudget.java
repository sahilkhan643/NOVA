package com.nova.budget.entity;

import com.nova.auth.entity.UserAccount;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "shopping_budgets")
public class ShoppingBudget {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount user;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(length = 500)
    private String priorities;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "budget", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BudgetItem> items = new ArrayList<>();

    protected ShoppingBudget() {}

    public ShoppingBudget(UserAccount user, String name, BigDecimal amount, String currency, String priorities) {
        this.user = user; this.name = name.strip(); this.amount = amount;
        this.currency = currency.toUpperCase(); this.priorities = priorities == null ? null : priorities.strip();
    }

    @PrePersist void beforeInsert() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate void beforeUpdate() { updatedAt = Instant.now(); }

    public void addItem(BudgetItem item) { items.add(item); item.setBudget(this); }
    public void removeItem(BudgetItem item) { items.remove(item); item.setBudget(null); }
    public Long getId() { return id; }
    public UserAccount getUser() { return user; }
    public String getName() { return name; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getPriorities() { return priorities; }
    public List<BudgetItem> getItems() { return items; }
    public void update(String name, BigDecimal amount, String priorities) {
        if (name != null) this.name = name.strip();
        if (amount != null) this.amount = amount;
        if (priorities != null) this.priorities = priorities.strip();
    }
}
