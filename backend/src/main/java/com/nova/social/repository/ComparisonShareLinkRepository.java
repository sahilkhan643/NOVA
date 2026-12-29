package com.nova.social.repository;

import com.nova.social.entity.ComparisonShareLink;
import java.util.Optional;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ComparisonShareLinkRepository extends JpaRepository<ComparisonShareLink, Long> {
    Optional<ComparisonShareLink> findByTokenHash(String tokenHash);
    List<ComparisonShareLink> findAllByCreator_IdAndRevokedAtIsNullOrderByCreatedAtDesc(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select link from ComparisonShareLink link where link.tokenHash = :hash")
    Optional<ComparisonShareLink> findByTokenHashForUpdate(@Param("hash") String tokenHash);
}
