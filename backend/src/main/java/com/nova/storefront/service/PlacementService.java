package com.nova.storefront.service;

import com.nova.catalog.entity.Product;
import com.nova.catalog.repository.*;
import com.nova.storefront.dto.*;
import com.nova.storefront.entity.*;
import com.nova.storefront.repository.*;
import java.time.Instant;
import java.util.*;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PlacementService {
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final HomepageSectionRepository sections;
    private final ProductPlacementRepository placements;
    public PlacementService(ProductRepository products, CategoryRepository categories, BrandRepository brands,
            HomepageSectionRepository sections, ProductPlacementRepository placements) {
        this.products=products; this.categories=categories; this.brands=brands; this.sections=sections; this.placements=placements;
    }
    public PlacementResponse get(long id) {
        Product p=product(id);
        return PlacementResponse.from(p, placements.findAllByProductId(id).stream().map(ProductPlacement::getSectionId).toList());
    }
    @Transactional
    @CacheEvict(cacheNames={"catalog-products","catalog-product","search-suggestions","admin-dashboard","storefront-homepage"}, allEntries=true)
    public PlacementResponse apply(long id, PlacementRequest r) {
        Product p=product(id);
        Instant now=Instant.now();
        if (!Set.of("DRAFT","PUBLISHED","ARCHIVED").contains(r.publicationStatus()) || r.displayPriority()<0)
            throw bad("Choose a valid publication status and priority.");
        if ("PUBLISHED".equals(r.publicationStatus()) && (!p.isActive() || (r.scheduledPublishAt()!=null && r.scheduledPublishAt().isAfter(now)))) validatePublication(p);
        if (r.offerPrice()!=null && (r.offerPrice().signum()<0 || r.offerPrice().compareTo(p.getPrice())>=0
                || r.offerStartAt()==null || r.offerEndAt()==null || !r.offerEndAt().isAfter(r.offerStartAt())
                || r.offerSource()==null || r.offerSource().isBlank()))
            throw bad("An offer needs a lower price, valid start and end times, and a source.");
        List<Long> ids=r.sectionIds()==null ? List.of() : r.sectionIds();
        if (new HashSet<>(ids).size()!=ids.size()) throw bad("Duplicate section assignments are not allowed.");
        for (Long sectionId: ids) {
            HomepageSection s=sections.findById(sectionId).orElseThrow(()->bad("Section does not exist."));
            if (!"MANUAL".equals(s.getSelectionMode())) throw bad("Only manually selected sections accept product assignments.");
        }
        p.configurePlacement(r.publicationStatus(),r.showOnHomepage(),r.showOnCategory(),r.showOnBrand(),
            r.displayPriority(),r.scheduledPublishAt(),r.offerPrice(),r.offerPrice()==null?null:r.offerStartAt(),
            r.offerPrice()==null?null:r.offerEndAt(),r.offerPrice()==null?null:r.offerSource().strip(),now);
        List<ProductPlacement> existing=placements.findAllByProductId(id);
        for (ProductPlacement old: existing) {
            if (!ids.contains(old.getSectionId())) placements.delete(old);
            else if (old.getDisplayPriority()!=r.displayPriority()) old.setDisplayPriority(r.displayPriority());
        }
        Set<Long> existingIds=new HashSet<>();
        existing.forEach(x->existingIds.add(x.getSectionId()));
        for (Long sectionId:ids) if (!existingIds.contains(sectionId))
            placements.save(new ProductPlacement(id,sectionId,r.displayPriority(),null,null));
        return PlacementResponse.from(p,ids);
    }
    @Transactional
    @CacheEvict(cacheNames={"catalog-products","catalog-product","search-suggestions","admin-dashboard","storefront-homepage"}, allEntries=true)
    public void setStatus(long id, String status) {
        PlacementResponse old=get(id);
        apply(id,new PlacementRequest(status,old.showOnHomepage(),old.showOnCategory(),old.showOnBrand(),
            old.displayPriority(),null,old.sectionIds(),old.offerPrice(),old.offerStartAt(),old.offerEndAt(),old.offerSource()));
    }
    public void validatePublication(Product p) {
        if (!categories.findBySlugAndActiveTrue(p.getCategorySlug()).isPresent()
            || !brands.findByNameIgnoreCaseAndActiveTrue(p.getBrand()).isPresent()
            || p.getName().isBlank() || p.getDescription().isBlank() || p.getPrice().signum()<0 || p.getStockQuantity()<0
            || p.getPriceSourceRecord()==null || p.getPriceSourceRecord().isBlank())
            throw bad("Publication requires an active brand and category, valid details and a recorded price source.");
        if (p.getImageUrl()!=null && !p.getImageUrl().isBlank() && (!"ACTIVE".equals(p.getImageStatus())
            || !"APPROVED".equals(p.getImageModerationStatus()) || !p.isImageUsageRightsConfirmed()))
            throw bad("Approve the image and confirm its rights before publishing, or remove the image.");
    }
    private Product product(long id) { return products.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Product not found")); }
    private static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,message); }
}
