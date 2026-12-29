package com.nova.budget.controller;

import com.nova.budget.dto.BudgetCreateRequest;
import com.nova.budget.dto.BudgetItemRequest;
import com.nova.budget.dto.BudgetResponse;
import com.nova.budget.dto.BudgetUpdateRequest;
import com.nova.budget.dto.BudgetSuggestionResponse;
import com.nova.budget.service.BudgetService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/budgets")
public class BudgetController {
    private final BudgetService budgets;
    public BudgetController(BudgetService budgets) { this.budgets = budgets; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BudgetResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody BudgetCreateRequest request) {
        return budgets.create(userId(jwt), request);
    }

    @GetMapping
    public List<BudgetResponse> list(@AuthenticationPrincipal Jwt jwt) { return budgets.list(userId(jwt)); }

    @GetMapping("/{budgetId}")
    public BudgetResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long budgetId) {
        return budgets.get(userId(jwt), budgetId);
    }

    @PatchMapping("/{budgetId}")
    public BudgetResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long budgetId,
                                 @Valid @RequestBody BudgetUpdateRequest request) {
        return budgets.update(userId(jwt), budgetId, request);
    }

    @DeleteMapping("/{budgetId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long budgetId) {
        budgets.delete(userId(jwt), budgetId);
    }

    @PostMapping("/{budgetId}/items")
    public BudgetResponse addItem(@AuthenticationPrincipal Jwt jwt, @PathVariable Long budgetId,
                                  @Valid @RequestBody BudgetItemRequest request) {
        return budgets.addItem(userId(jwt), budgetId, request);
    }

    @DeleteMapping("/{budgetId}/items/{itemId}")
    public BudgetResponse removeItem(@AuthenticationPrincipal Jwt jwt, @PathVariable Long budgetId,
                                     @PathVariable Long itemId) {
        return budgets.removeItem(userId(jwt), budgetId, itemId);
    }

    @GetMapping("/{budgetId}/suggestions")
    public BudgetSuggestionResponse suggestions(@AuthenticationPrincipal Jwt jwt, @PathVariable Long budgetId) {
        return budgets.suggest(userId(jwt), budgetId);
    }

    private long userId(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
}
