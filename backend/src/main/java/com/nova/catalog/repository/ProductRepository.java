package com.nova.catalog.repository;

import com.nova.catalog.entity.Product;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    List<Product> findAllByPublicationStatusAndActiveFalseAndScheduledPublishAtLessThanEqual(String status, java.time.Instant now);
    @Query("select distinct lower(p.brand) from Product p where p.active=true and p.showOnBrand=true and p.categorySlug in :categories")
    List<String> storefrontBrandNames(@Param("categories") List<String> categories);
    boolean existsByImagePublicId(String imagePublicId);
    long countByActiveTrue();

    @Query("select product from Product product where product.active = true and " +
            "(lower(product.name) like lower(concat('%', :term, '%')) or " +
            "lower(product.brand) like lower(concat('%', :term, '%'))) order by product.name")
    List<Product> searchSuggestions(@Param("term") String term, Pageable pageable);
    Optional<Product> findBySlugAndActiveTrue(String slug);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    List<Product> findTop50ByActiveTrueOrderByNameAsc();
    List<Product> findTop200ByActiveTrueAndStockQuantityGreaterThanAndCurrencyIgnoreCaseOrderByPriceAsc(int stockQuantity, String currency);
    Optional<Product> findBySlug(String slug);
    List<Product> findAllByOrderByIdAsc();
    boolean existsByCategorySlugAndActiveTrue(String categorySlug);
    boolean existsByCategorySlug(String categorySlug);
    boolean existsByBrandIgnoreCaseAndActiveTrue(String brand);
    boolean existsByBrandIgnoreCase(String brand);
    @Modifying
    @Query("update Product p set p.brand = :newName where lower(p.brand) = lower(:oldName)")
    int renameBrand(@Param("oldName") String oldName, @Param("newName") String newName);
}
