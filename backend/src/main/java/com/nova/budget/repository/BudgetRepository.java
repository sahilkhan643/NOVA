package com.nova.budget.repository;

import com.nova.budget.entity.ShoppingBudget;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BudgetRepository extends JpaRepository<ShoppingBudget, Long> {
    List<ShoppingBudget> findAllByUser_IdOrderByCreatedAtDesc(Long userId);
    Optional<ShoppingBudget> findByIdAndUser_Id(Long id, Long userId);
}
