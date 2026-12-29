package com.nova.budget.service;

import com.nova.auth.repository.UserAccountRepository;
import com.nova.budget.dto.BudgetCreateRequest;
import com.nova.budget.dto.BudgetItemRequest;
import com.nova.budget.dto.BudgetResponse;
import com.nova.budget.dto.BudgetUpdateRequest;
import com.nova.budget.dto.BudgetSuggestionResponse;
import com.nova.budget.entity.BudgetItem;
import com.nova.budget.entity.ShoppingBudget;
import com.nova.budget.repository.BudgetRepository;
import com.nova.ai.dto.BudgetAdvisorResponse;
import com.nova.ai.service.BudgetAdvisorClient;
import com.nova.catalog.dto.ProductResponse;
import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.ProductRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class BudgetService {
    private final BudgetRepository budgets;
    private final ProductRepository products;
    private final UserAccountRepository users;
    private final BudgetAdvisorClient advisor;

    public BudgetService(BudgetRepository budgets, ProductRepository products, UserAccountRepository users,
                         BudgetAdvisorClient advisor) {
        this.budgets = budgets; this.products = products; this.users = users; this.advisor = advisor;
    }

    public BudgetResponse create(Long userId, BudgetCreateRequest request) {
        var user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
        return BudgetResponse.from(budgets.save(new ShoppingBudget(user, request.name(), request.amount(),
                request.currency(), request.priorities())));
    }

    @Transactional(readOnly = true)
    public List<BudgetResponse> list(Long userId) {
        return budgets.findAllByUser_IdOrderByCreatedAtDesc(userId).stream().map(BudgetResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BudgetResponse get(Long userId, Long budgetId) {
        return BudgetResponse.from(owned(userId, budgetId));
    }

    public BudgetResponse update(Long userId, Long budgetId, BudgetUpdateRequest request) {
        ShoppingBudget budget = owned(userId, budgetId);
        budget.update(request.name(), request.amount(), request.priorities());
        return BudgetResponse.from(budget);
    }

    public void delete(Long userId, Long budgetId) {
        budgets.delete(owned(userId, budgetId));
    }

    public BudgetResponse addItem(Long userId, Long budgetId, BudgetItemRequest request) {
        ShoppingBudget budget = owned(userId, budgetId);
        Product product = products.findById(request.productId()).filter(Product::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (!product.getCurrency().equalsIgnoreCase(budget.getCurrency())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product and budget currencies must match");
        }
        BudgetItem current = budget.getItems().stream()
                .filter(item -> item.getProduct().getId().equals(product.getId())).findFirst().orElse(null);
        int nextQuantity = request.quantity() + (current == null ? 0 : current.getPlannedQuantity());
        if (nextQuantity > 50) throw new ResponseStatusException(HttpStatus.CONFLICT, "Planned quantity cannot exceed 50");
        if (current == null) budget.addItem(new BudgetItem(product, nextQuantity));
        else current.setPlannedQuantity(nextQuantity);
        return BudgetResponse.from(budget);
    }

    public BudgetResponse removeItem(Long userId, Long budgetId, Long itemId) {
        ShoppingBudget budget = owned(userId, budgetId);
        BudgetItem item = budget.getItems().stream().filter(value -> value.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget item not found"));
        budget.removeItem(item);
        return BudgetResponse.from(budget);
    }

    @Transactional(readOnly = true)
    public BudgetSuggestionResponse suggest(Long userId, Long budgetId) {
        ShoppingBudget budget = owned(userId, budgetId);
        BudgetResponse snapshot = BudgetResponse.from(budget);
        var available = snapshot.remaining().max(java.math.BigDecimal.ZERO);
        var selectedIds = budget.getItems().stream().map(item -> item.getProduct().getId()).collect(java.util.stream.Collectors.toSet());
        List<Product> candidates = available.signum() == 0 ? List.of()
                : products.findTop200ByActiveTrueAndStockQuantityGreaterThanAndCurrencyIgnoreCaseOrderByPriceAsc(
                        0, budget.getCurrency()).stream()
                        .filter(product -> !selectedIds.contains(product.getId()))
                        .filter(product -> product.getPrice().compareTo(available) <= 0)
                        .toList();
        BudgetAdvisorResponse ranked = advisor.suggest(available, budget.getCurrency(), budget.getPriorities(), candidates);
        var byId = candidates.stream().collect(java.util.stream.Collectors.toMap(Product::getId, product -> product));
        var options = ranked.options().stream().map(option -> {
            Product product = byId.get(option.productId());
            return new BudgetSuggestionResponse.Option(ProductResponse.from(product), product.getPrice(),
                    option.reason(), "catalogue:" + product.getId());
        }).toList();
        return new BudgetSuggestionResponse(available, budget.getCurrency(), ranked.summary(), ranked.modelVersion(),
                options, ranked.limitations());
    }

    private ShoppingBudget owned(Long userId, Long budgetId) {
        return budgets.findByIdAndUser_Id(budgetId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget not found"));
    }
}
