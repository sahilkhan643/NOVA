package com.nova.rewards.repository;

import com.nova.rewards.entity.Referral;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReferralRepository extends JpaRepository<Referral, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select referral from Referral referral where referral.referred.id = :userId")
    Optional<Referral> findByReferredUserForUpdate(@Param("userId") Long userId);

    long countByReferrer_Id(Long referrerId);
    long countByReferrer_IdAndStatus(Long referrerId, String status);
}
