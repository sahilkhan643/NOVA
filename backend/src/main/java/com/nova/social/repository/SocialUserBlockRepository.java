package com.nova.social.repository;

import com.nova.social.entity.SocialUserBlock;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialUserBlockRepository extends JpaRepository<SocialUserBlock, Long> {
    boolean existsByBlocker_IdAndBlocked_Id(Long blockerId, Long blockedId);
    Optional<SocialUserBlock> findByBlocker_IdAndBlocked_Id(Long blockerId, Long blockedId);
    List<SocialUserBlock> findAllByBlocker_IdAndBlocked_IdIn(Long blockerId, Collection<Long> blockedIds);
    List<SocialUserBlock> findAllByBlocker_IdOrderByIdDesc(Long blockerId);
}
