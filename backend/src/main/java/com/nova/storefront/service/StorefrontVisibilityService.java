package com.nova.storefront.service;
import com.nova.catalog.repository.*;
import java.util.List;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
@Service
public class StorefrontVisibilityService {
    private final CategoryRepository categories; private final BrandRepository brands;
    public StorefrontVisibilityService(CategoryRepository categories, BrandRepository brands) {
        this.categories=categories; this.brands=brands;
    }
    public record Item(Long id,String name,String slug,boolean active,boolean visible) {}
    @Transactional(readOnly=true)
    public List<Item> categories() { return categories.findAllByOrderByNameAsc().stream()
        .map(x->new Item(x.getId(),x.getName(),x.getSlug(),x.isActive(),x.isShowOnStorefront())).toList(); }
    @Transactional(readOnly=true)
    public List<Item> brands() { return brands.findAllByOrderByNameAsc().stream()
        .map(x->new Item(x.getId(),x.getName(),x.getSlug(),x.isActive(),x.isShowOnStorefront())).toList(); }
    @Transactional
    @CacheEvict(cacheNames={"catalog-categories","catalog-brands","catalog-products","catalog-product","catalog-category-tree","storefront-homepage"},allEntries=true)
    public void set(String kind,long id,boolean visible) {
        if ("categories".equals(kind)) categories.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND)).setShowOnStorefront(visible);
        else if ("brands".equals(kind)) brands.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND)).setShowOnStorefront(visible);
        else throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose categories or brands.");
    }
}
