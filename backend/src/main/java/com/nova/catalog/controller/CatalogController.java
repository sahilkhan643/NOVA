package com.nova.catalog.controller;

import com.nova.catalog.dto.CategoryResponse;
import com.nova.catalog.dto.AdminProductRequest;
import com.nova.catalog.dto.AdminProductResponse;
import com.nova.catalog.dto.AdminProductStatusRequest;
import com.nova.catalog.dto.BrandRequest;
import com.nova.catalog.dto.BrandResponse;
import com.nova.catalog.dto.BrandStatusRequest;
import com.nova.catalog.dto.CategoryRequest;
import com.nova.catalog.dto.CategoryStatusRequest;
import com.nova.catalog.dto.PageResponse;
import com.nova.catalog.dto.ProductResponse;
import com.nova.catalog.dto.SearchSuggestionResponse;
import com.nova.catalog.service.CatalogService;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {
    private final CatalogService catalog;

    public CatalogController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/products")
    public PageResponse<ProductResponse> products(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String brand,
            @RequestParam(defaultValue = "relevance") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size) {
        return catalog.search(q, category, brand, sort, page, size);
    }

    @GetMapping("/products/suggestions")
    public List<SearchSuggestionResponse> suggestions(@RequestParam String q) {
        return catalog.searchSuggestions(q);
    }

    @GetMapping("/products/{slug}")
    public ProductResponse product(@PathVariable String slug) {
        return catalog.get(slug);
    }

    @GetMapping("/categories")
    public List<CategoryResponse> categories() {
        return catalog.categories();
    }

    @GetMapping("/brands")
    public List<BrandResponse> brands(@RequestParam(required=false) String category) {
        return category==null || category.isBlank() ? catalog.brands() : catalog.brandsForCategory(category);
    }

    @GetMapping("/admin/categories")
    public List<CategoryResponse> adminCategories() { return catalog.adminCategories(); }

    @PostMapping("/admin/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse createCategory(@Valid @RequestBody CategoryRequest request) {
        return catalog.createCategory(request);
    }

    @PatchMapping("/admin/categories/{categoryId}")
    public CategoryResponse updateCategory(@PathVariable Long categoryId, @Valid @RequestBody CategoryRequest request) {
        return catalog.updateCategory(categoryId, request);
    }

    @PatchMapping("/admin/categories/{categoryId}/status")
    public CategoryResponse setCategoryStatus(@PathVariable Long categoryId, @RequestBody CategoryStatusRequest request) {
        return catalog.setCategoryActive(categoryId, request.active());
    }

    @GetMapping("/admin/brands")
    public List<BrandResponse> adminBrands() { return catalog.adminBrands(); }

    @PostMapping("/admin/brands")
    @ResponseStatus(HttpStatus.CREATED)
    public BrandResponse createBrand(@Valid @RequestBody BrandRequest request) {
        return catalog.createBrand(request);
    }

    @PatchMapping("/admin/brands/{brandId}")
    public BrandResponse updateBrand(@PathVariable Long brandId, @Valid @RequestBody BrandRequest request) {
        return catalog.updateBrand(brandId, request);
    }

    @PatchMapping("/admin/brands/{brandId}/status")
    public BrandResponse setBrandStatus(@PathVariable Long brandId, @RequestBody BrandStatusRequest request) {
        return catalog.setBrandActive(brandId, request.active());
    }

    @DeleteMapping("/admin/brands/{brandId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBrand(@PathVariable Long brandId) {
        catalog.deleteBrand(brandId);
    }

    @GetMapping("/admin/products")
    public List<AdminProductResponse> adminProducts() { return catalog.adminProducts(); }

    @PostMapping("/admin/products")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminProductResponse createProduct(@Valid @RequestBody AdminProductRequest request) {
        return catalog.createProduct(request);
    }

    @PatchMapping("/admin/products/{productId}")
    public AdminProductResponse updateProduct(@PathVariable Long productId, @Valid @RequestBody AdminProductRequest request) {
        return catalog.updateProduct(productId, request);
    }

    @PatchMapping("/admin/products/{productId}/status")
    public AdminProductResponse setProductStatus(@PathVariable Long productId, @RequestBody AdminProductStatusRequest request) {
        return catalog.setProductActive(productId, request.active());
    }
}
