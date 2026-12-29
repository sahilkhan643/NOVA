package com.nova.catalog.repository;

import com.nova.catalog.entity.Brand;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BrandRepository extends JpaRepository<Brand, Long> {
    List<Brand> findAllByActiveTrueOrderByNameAsc();
    List<Brand> findAllByOrderByNameAsc();
    List<Brand> findTop5ByActiveTrueAndNameContainingIgnoreCaseOrderByNameAsc(String name);
    Optional<Brand> findBySlugAndActiveTrue(String slug);
    Optional<Brand> findBySlug(String slug);
    Optional<Brand> findByNameIgnoreCaseAndActiveTrue(String name);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Brand b where b.id = :id")
    Optional<Brand> findByIdForUpdate(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select b from Brand b where lower(b.name) = lower(:name) and b.active = true")
    Optional<Brand> findActiveByNameForShare(@Param("name") String name);
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select b from Brand b where b.id = :id")
    Optional<Brand> findByIdForShare(@Param("id") Long id);
    boolean existsBySlug(String slug);
    boolean existsByNameIgnoreCase(String name);
}
