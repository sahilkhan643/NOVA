package com.nova.beautyimport.repository;

import com.nova.beautyimport.entity.BeautyImportItem;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.QueryHint;

public interface BeautyImportItemRepository extends JpaRepository<BeautyImportItem, Long> {
    List<BeautyImportItem> findAllByBatchIdOrderByIdAsc(Long batchId);

    long countByBatchIdAndStatus(Long batchId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @org.springframework.data.jpa.repository.Query("select item from BeautyImportItem item where item.id = :itemId and item.batchId = :batchId")
    Optional<BeautyImportItem> findForUpdate(@Param("batchId") Long batchId, @Param("itemId") Long itemId);
}
