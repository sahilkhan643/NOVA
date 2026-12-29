package com.nova.rewards.repository;

import com.nova.rewards.entity.RewardLedgerEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RewardLedgerRepository extends JpaRepository<RewardLedgerEntry, Long> {
    boolean existsByOrder_IdAndEventType(Long orderId, String eventType);
    List<RewardLedgerEntry> findTop100ByUser_IdOrderByCreatedAtDesc(Long userId);
    long countByUser_IdAndEventType(Long userId, String eventType);

    @Query("select coalesce(sum(entry.pointsDelta), 0) from RewardLedgerEntry entry where entry.user.id = :userId")
    long balance(@Param("userId") Long userId);
}
