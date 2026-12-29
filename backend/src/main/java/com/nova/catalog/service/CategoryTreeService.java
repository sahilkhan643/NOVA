package com.nova.catalog.service;

import com.nova.catalog.entity.Category;
import com.nova.catalog.repository.CategoryRepository;
import java.util.*;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
public class CategoryTreeService {
    private final CategoryRepository categories;

    public CategoryTreeService(CategoryRepository categories) { this.categories = categories; }

    @Cacheable(cacheNames = "catalog-category-tree", key = "#p0")
    public List<String> categoryTreeSlugs(String selectedSlug) {
        List<Category> activeCategories = categories.findAllByActiveTrueOrderByNameAsc().stream()
                .filter(Category::isShowOnStorefront).toList();
        Category selected = activeCategories.stream()
                .filter(category -> category.getSlug().equals(selectedSlug))
                .findFirst()
                .orElse(null);
        if (selected == null) return List.of(selectedSlug);

        Map<Long, List<Category>> childrenByParent = new HashMap<>();
        for (Category category : activeCategories) {
            if (category.getParentId() != null) {
                childrenByParent.computeIfAbsent(category.getParentId(), ignored -> new ArrayList<>()).add(category);
            }
        }

        Set<String> slugs = new LinkedHashSet<>();
        Deque<Category> pending = new ArrayDeque<>();
        pending.add(selected);
        while (!pending.isEmpty()) {
            Category current = pending.removeFirst();
            if (!slugs.add(current.getSlug())) continue;
            pending.addAll(childrenByParent.getOrDefault(current.getId(), List.of()));
        }
        return List.copyOf(slugs);
    }

}
