package com.nova.catalog.service;

import com.nova.catalog.dto.CategoryResponse;
import com.nova.catalog.dto.CategoryRequest;
import com.nova.catalog.dto.BrandRequest;
import com.nova.catalog.dto.BrandResponse;
import com.nova.catalog.dto.AdminProductRequest;
import com.nova.catalog.dto.AdminProductResponse;
import com.nova.catalog.dto.PageResponse;
import com.nova.catalog.dto.ProductResponse;
import com.nova.catalog.dto.SearchSuggestionResponse;
import com.nova.catalog.entity.Product;
import com.nova.catalog.entity.Category;
import com.nova.catalog.entity.Brand;
import com.nova.catalog.repository.BrandRepository;
import com.nova.catalog.repository.CategoryRepository;
import com.nova.catalog.repository.ProductRepository;
import com.nova.price.dto.PriceObservationRequest;
import com.nova.price.service.PriceTrackingService;
import com.nova.images.service.MediaAssetService;
import com.nova.storefront.service.PlacementService;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CatalogService {
    private final CategoryTreeService categoryTree;
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final PriceTrackingService priceTracking;
    private final MediaAssetService mediaAssets;
    private final PlacementService placementService;

    public CatalogService(ProductRepository products, CategoryRepository categories, BrandRepository brands,
                          PriceTrackingService priceTracking, MediaAssetService mediaAssets, CategoryTreeService categoryTree,
                          PlacementService placementService) {
        this.categoryTree = categoryTree;
        this.products = products;
        this.categories = categories;
        this.brands = brands;
        this.priceTracking = priceTracking;
        this.mediaAssets = mediaAssets;
        this.placementService = placementService;
    }

    public PageResponse<ProductResponse> search(String q, String category, String brand, String sort, int page, int size) {
        if (page < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be zero or greater");
        if (size < 1 || size > 48) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Size must be between 1 and 48");
        Sort order = switch (sort == null ? "relevance" : sort.toLowerCase(Locale.ROOT)) {
            case "price-asc" -> Sort.by(Sort.Direction.ASC, "price");
            case "price-desc" -> Sort.by(Sort.Direction.DESC, "price");
            case "name" -> Sort.by(Sort.Direction.ASC, "name");
            default -> Sort.by(Sort.Direction.ASC, "id");
        };
        Pageable pageable = PageRequest.of(page, size, order);
        String query = clean(q);
        String rawCategoryFilter = clean(category);
        String categoryFilter = rawCategoryFilter == null ? null : rawCategoryFilter.toLowerCase(Locale.ROOT);
        String brandFilter = clean(brand);
        if (categoryFilter != null && categories.findBySlugAndActiveTrue(categoryFilter)
                .filter(Category::isShowOnStorefront).isEmpty()) return PageResponse.from(org.springframework.data.domain.Page.empty(pageable));
        if (brandFilter != null && brands.findByNameIgnoreCaseAndActiveTrue(brandFilter)
                .filter(Brand::isShowOnStorefront).isEmpty()) return PageResponse.from(org.springframework.data.domain.Page.empty(pageable));
        List<String> categorySlugs = categoryFilter == null ? List.of() : categoryTree.categoryTreeSlugs(categoryFilter);
        Specification<Product> filters = (root, criteriaQuery, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.isTrue(root.get("active")));
            if (categoryFilter != null) {
                predicates.add(builder.isTrue(root.get("showOnCategory")));
                predicates.add(root.get("categorySlug").in(categorySlugs));
            }
            if (brandFilter != null) {
                predicates.add(builder.isTrue(root.get("showOnBrand")));
                predicates.add(builder.equal(builder.lower(root.<String>get("brand")), brandFilter.toLowerCase(Locale.ROOT)));
            }
            if (query != null) {
                String pattern = "%" + query.toLowerCase(Locale.ROOT) + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.<String>get("name")), pattern),
                        builder.like(builder.lower(root.<String>get("brand")), pattern),
                        builder.like(builder.lower(root.<String>get("description")), pattern),
                        builder.like(builder.lower(root.<String>get("featureSummary")), pattern)));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        Page<Product> found = products.findAll(filters, pageable);
        return PageResponse.from(found.map(ProductResponse::from));
    }

    public ProductResponse get(String slug) {
        Product product = products.findBySlugAndActiveTrue(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        return ProductResponse.from(product);
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        Product product = products.findById(id).filter(Product::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        return ProductResponse.from(product);
    }

    @Cacheable(cacheNames = "search-suggestions", keyGenerator = "catalogSearchKeyGenerator")
    @Transactional(readOnly = true)
    public List<SearchSuggestionResponse> searchSuggestions(String q) {
        String term = clean(q);
        if (term == null || term.length() < 2) return List.of();
        if (term.length() > 80) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search suggestion query is too long");
        List<SearchSuggestionResponse> results = new ArrayList<>();
        brands.findTop5ByActiveTrueAndNameContainingIgnoreCaseOrderByNameAsc(term).stream()
                .map(brand -> new SearchSuggestionResponse("BRAND", brand.getName(), brand.getSlug(), brand.getId()))
                .forEach(results::add);
        products.searchSuggestions(term, PageRequest.of(0, 8)).stream()
                .filter(product -> results.stream().noneMatch(item -> item.kind().equals("PRODUCT") && item.id().equals(product.getId())))
                .map(product -> new SearchSuggestionResponse("PRODUCT", product.getName(), product.getSlug(), product.getId()))
                .limit(8).forEach(results::add);
        return results.stream().limit(10).toList();
    }

    @Cacheable(cacheNames = "catalog-categories", key = "'active-media-v2'")
    public List<CategoryResponse> categories() {
        return categoryResponses(categories.findAllByActiveTrueOrderByNameAsc().stream().filter(Category::isShowOnStorefront).toList());
    }

    public List<CategoryResponse> adminCategories() {
        return categoryResponses(categories.findAllByOrderByNameAsc());
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-categories", "catalog-category-tree", "catalog-products", "search-suggestions", "admin-dashboard"}, allEntries = true)
    public CategoryResponse createCategory(CategoryRequest request) {
        String slug = cleanRequired(request.slug()).toLowerCase(Locale.ROOT);
        if (categories.existsBySlug(slug)) throw new ResponseStatusException(HttpStatus.CONFLICT, "A category already uses this slug");
        Long parentId = validateParent(request.parentId(), null);
        return categoryResponse(categories.save(new Category(slug, cleanRequired(request.name()), parentId)));
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-categories", "catalog-category-tree", "catalog-products", "search-suggestions", "admin-dashboard"}, allEntries = true)
    public CategoryResponse updateCategory(Long categoryId, CategoryRequest request) {
        Category category = categories.findById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
        String slug = cleanRequired(request.slug()).toLowerCase(Locale.ROOT);
        categories.findBySlug(slug).filter(existing -> !existing.getId().equals(categoryId)).ifPresent(existing -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A category already uses this slug");
        });
        if (!slug.equals(category.getSlug()) && products.existsByCategorySlug(category.getSlug())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A category slug cannot change while products reference it");
        }
        category.update(slug, cleanRequired(request.name()), validateParent(request.parentId(), categoryId));
        return categoryResponse(category);
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-categories", "catalog-category-tree", "catalog-products", "search-suggestions", "admin-dashboard"}, allEntries = true)
    public CategoryResponse setCategoryActive(Long categoryId, boolean active) {
        Category category = categories.findById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
        if (!active && (products.existsByCategorySlugAndActiveTrue(category.getSlug()) || categories.existsByParentIdAndActiveTrue(categoryId))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hide active products and child categories before deactivating this category");
        }
        category.setActive(active);
        return categoryResponse(category);
    }

    @Cacheable(cacheNames = "catalog-brands", key = "'active-media-v2'")
    public List<BrandResponse> brands() {
        return brandResponses(brands.findAllByActiveTrueOrderByNameAsc().stream().filter(Brand::isShowOnStorefront).toList());
    }

    public List<BrandResponse> brandsForCategory(String slug) {
        if (categories.findBySlugAndActiveTrue(slug).filter(Category::isShowOnStorefront).isEmpty()) return List.of();
        var names=new java.util.HashSet<>(products.storefrontBrandNames(categoryTree.categoryTreeSlugs(slug)));
        return brandResponses(brands.findAllByActiveTrueOrderByNameAsc().stream()
            .filter(Brand::isShowOnStorefront).filter(b->names.contains(b.getName().toLowerCase(Locale.ROOT))).toList());
    }

    public List<BrandResponse> adminBrands() {
        return brandResponses(brands.findAllByOrderByNameAsc());
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-brands", "catalog-products", "admin-dashboard"}, allEntries = true)
    public BrandResponse createBrand(BrandRequest request) {
        String slug = cleanRequired(request.slug()).toLowerCase(Locale.ROOT);
        String name = cleanRequired(request.name());
        if (brands.existsBySlug(slug) || brands.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A brand already uses this name or slug");
        }
        return brandResponse(brands.save(new Brand(slug, name, cleanOptional(request.websiteUrl()))));
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-brands", "catalog-products", "catalog-product", "search-suggestions", "admin-dashboard"}, allEntries = true)
    public BrandResponse updateBrand(Long brandId, BrandRequest request) {
        Brand brand = brands.findByIdForUpdate(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand not found"));
        String slug = cleanRequired(request.slug()).toLowerCase(Locale.ROOT);
        String name = cleanRequired(request.name());
        brands.findBySlug(slug).filter(existing -> !existing.getId().equals(brandId)).ifPresent(existing -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A brand already uses this slug");
        });
        if (brands.existsByNameIgnoreCase(name) && !brand.getName().equalsIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A brand already uses this name");
        }
        if (!brand.getName().equals(name)) products.renameBrand(brand.getName(), name);
        brand.update(slug, name, cleanOptional(request.websiteUrl()));
        return brandResponse(brand);
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-brands", "catalog-products", "admin-dashboard"}, allEntries = true)
    public BrandResponse setBrandActive(Long brandId, boolean active) {
        Brand brand = brands.findByIdForUpdate(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand not found"));
        if (!active && products.existsByBrandIgnoreCaseAndActiveTrue(brand.getName())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hide active products using this brand before deactivating it");
        }
        brand.setActive(active);
        return brandResponse(brand);
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-brands", "catalog-products", "catalog-product", "search-suggestions", "admin-dashboard"}, allEntries = true)
    public void deleteBrand(Long brandId) {
        Brand brand = brands.findByIdForUpdate(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand not found"));
        if (products.existsByBrandIgnoreCase(brand.getName()) || mediaAssets.hasBrandMedia(brandId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Brands referenced by products or media cannot be deleted");
        }
        brands.delete(brand);
    }

    public List<ProductResponse> advisorCandidates() {
        return products.findTop50ByActiveTrueOrderByNameAsc().stream()
                .map(ProductResponse::from).filter(ProductResponse::inStock).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminProductResponse> adminProducts() {
        return products.findAllByOrderByIdAsc().stream().map(AdminProductResponse::from).toList();
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "search-suggestions", "admin-dashboard"}, allEntries = true)
    public AdminProductResponse createProduct(AdminProductRequest request) {
        requireCategory(request.categorySlug());
        String brand = requireBrand(request.brand());
        if (products.findBySlug(request.slug().strip().toLowerCase(Locale.ROOT)).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A product already uses this slug");
        }
        Product product = new Product(cleanRequired(request.slug()).toLowerCase(Locale.ROOT), cleanRequired(request.name()),
                brand, cleanRequired(request.categorySlug()).toLowerCase(Locale.ROOT),
                cleanRequired(request.description()), cleanOptional(request.featureSummary()), request.price(),
                request.currency(), request.stockQuantity(), cleanRequired(request.imageTone()));
        product.setPriceSourceRecord(cleanRequired(request.priceSource()));
        Product saved = products.save(product);
        priceTracking.observe(saved.getId(), new PriceObservationRequest(request.price(), request.currency(), request.priceSource()));
        if (request.placement() != null) placementService.apply(saved.getId(), request.placement());
        return AdminProductResponse.from(saved);
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "search-suggestions", "admin-dashboard"}, allEntries = true)
    public AdminProductResponse updateProduct(Long productId, AdminProductRequest request) {
        Product product = products.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (!request.currency().equals(product.getCurrency())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product currency cannot be changed after listing creation");
        }
        String slug = cleanRequired(request.slug()).toLowerCase(Locale.ROOT);
        products.findBySlug(slug).filter(existing -> !existing.getId().equals(productId)).ifPresent(existing -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A product already uses this slug");
        });
        requireCategory(request.categorySlug());
        String brand = requireBrand(request.brand());
        var offer = request.placement() == null ? product.getOfferPrice() : request.placement().offerPrice();
        if (offer != null && offer.compareTo(request.price()) >= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer price must be below the listing price.");
        }
        if (request.price().compareTo(product.getPrice()) != 0) {
            priceTracking.observe(productId, new PriceObservationRequest(request.price(), request.currency(), request.priceSource()));
        }
        product.updateListing(slug, cleanRequired(request.name()), brand,
                cleanRequired(request.categorySlug()).toLowerCase(Locale.ROOT), cleanRequired(request.description()),
                cleanOptional(request.featureSummary()), request.price(), request.currency(), request.stockQuantity(),
                cleanRequired(request.imageTone()));
        product.setPriceSourceRecord(cleanRequired(request.priceSource()));
        if (request.placement() != null) placementService.apply(productId, request.placement());
        return AdminProductResponse.from(product);
    }

    @Transactional
    @CacheEvict(cacheNames = {"catalog-products", "catalog-product", "search-suggestions", "admin-dashboard"}, allEntries = true)
    public AdminProductResponse setProductActive(Long productId, boolean active) {
        Product product = products.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (active) {
            requireCategory(product.getCategorySlug());
            requireBrand(product.getBrand());
        }
        placementService.setStatus(productId, active ? "PUBLISHED" : "ARCHIVED");
        return AdminProductResponse.from(product);
    }

    private void requireCategory(String slug) {
        categories.findBySlugAndActiveTrue(cleanRequired(slug).toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an active catalogue category"));
    }

    private CategoryResponse categoryResponse(Category category) {
        return CategoryResponse.from(category, mediaAssets.approvedCategoryImage(category.getId()));
    }

    private List<CategoryResponse> categoryResponses(List<Category> found) {
        Map<Long, String> images = mediaAssets.approvedCategoryImages(found.stream().map(Category::getId).toList());
        return found.stream().map(category -> CategoryResponse.from(category, images.get(category.getId()))).toList();
    }

    private BrandResponse brandResponse(Brand brand) {
        return BrandResponse.from(brand, mediaAssets.approvedBrandLogo(brand.getId()));
    }

    private List<BrandResponse> brandResponses(List<Brand> found) {
        Map<Long, String> images = mediaAssets.approvedBrandLogos(found.stream().map(Brand::getId).toList());
        return found.stream().map(brand -> BrandResponse.from(brand, images.get(brand.getId()))).toList();
    }

    private String requireBrand(String name) {
        return brands.findActiveByNameForShare(cleanRequired(name))
                .map(Brand::getName)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an active catalogue brand"));
    }

    private Long validateParent(Long parentId, Long currentId) {
        if (parentId == null) return null;
        Category parent = categories.findById(parentId)
                .filter(Category::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an active parent category"));
        java.util.Set<Long> seen = new java.util.HashSet<>();
        Category cursor = parent;
        while (cursor != null && seen.add(cursor.getId())) {
            if (currentId != null && currentId.equals(cursor.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A category cannot be its own ancestor");
            }
            Long nextId = cursor.getParentId();
            cursor = nextId == null ? null : categories.findById(nextId).orElse(null);
        }
        return parent.getId();
    }

    private String cleanRequired(String value) {
        return value == null ? "" : value.strip();
    }

    private String cleanOptional(String value) {
        String clean = cleanRequired(value);
        return clean.isEmpty() ? null : clean;
    }

    private String clean(String value) {
        if (value == null || value.isBlank()) return null;
        return value.strip().substring(0, Math.min(value.strip().length(), 100));
    }
}
