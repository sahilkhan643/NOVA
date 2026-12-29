package com.nova.budget.entity;

import com.nova.catalog.entity.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "budget_items")
public class BudgetItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false)
    private ShoppingBudget budget;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "planned_quantity", nullable = false)
    private int plannedQuantity;

    protected BudgetItem() {}
    public BudgetItem(Product product, int plannedQuantity) { this.product = product; this.plannedQuantity = plannedQuantity; }
    public Long getId() { return id; }
    public ShoppingBudget getBudget() { return budget; }
    public Product getProduct() { return product; }
    public int getPlannedQuantity() { return plannedQuantity; }
    public void setBudget(ShoppingBudget budget) { this.budget = budget; }
    public void setPlannedQuantity(int plannedQuantity) { this.plannedQuantity = plannedQuantity; }
}
