package com.nova.social.repository;

import com.nova.social.entity.SocialGroupInvite;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SocialGroupInviteRepository extends JpaRepository<SocialGroupInvite, Long> {
    Optional<SocialGroupInvite> findByIdAndGroup_Id(Long id, Long groupId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select invite from SocialGroupInvite invite where invite.tokenHash = :tokenHash and invite.revokedAt is null and invite.acceptedAt is null")
    Optional<SocialGroupInvite> findUsableForUpdate(@Param("tokenHash") String tokenHash);
}
