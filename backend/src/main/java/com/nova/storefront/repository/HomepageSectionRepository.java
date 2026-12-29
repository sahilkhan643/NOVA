package com.nova.storefront.repository;
import com.nova.storefront.entity.HomepageSection;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface HomepageSectionRepository extends JpaRepository<HomepageSection,Long> {
    List<HomepageSection> findAllByOrderByDisplayOrderAscIdAsc();
    List<HomepageSection> findAllByActiveTrueOrderByDisplayOrderAscIdAsc();
    Optional<HomepageSection> findBySlug(String slug);
}
