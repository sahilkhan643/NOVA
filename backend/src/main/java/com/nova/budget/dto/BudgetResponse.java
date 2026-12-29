package com.nova.budget.dto;

import com.nova.budget.entity.BudgetItem;
import com.nova.budget.entity.ShoppingBudget;
import com.nova.catalog.dto.ProductResponse;
import java.math.BigDecimal;
import java.util.List;

public record BudgetResponse(Long id, String name, BigDecimal amount, String currency, String priorities,
                             BigDecimal subtotal, BigDecimal remaining, boolean overBudget,
                             String excludedCosts, List<Item> items) {
    public record Item(Long itemId, ProductResponse product, int quantity, BigDecimal currentUnitPrice,
                       BigDecimal lineTotal) {}

    public static BudgetResponse from(ShoppingBudget budget) {
        List<Item> items = budget.getItems().stream().map(BudgetResponse::itemFrom).toList();
        BigDecimal subtotal = items.stream().map(Item::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = budget.getAmount().subtract(subtotal);
        return new BudgetResponse(budget.getId(), budget.getName(), budget.getAmount(), budget.getCurrency(),
                budget.getPriorities(), subtotal, remaining, remaining.signum() < 0,
                "Taxes, shipping, discounts and other charges are excluded.", items);
    }

    private static Item itemFrom(BudgetItem item) {
        var product = item.getProduct();
        BigDecimal line = product.getPrice().multiply(BigDecimal.valueOf(item.getPlannedQuantity()));
        return new Item(item.getId(), ProductResponse.from(product), item.getPlannedQuantity(), product.getPrice(), line);
    }
}
