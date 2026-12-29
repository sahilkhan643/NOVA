package com.nova.beautyimport.repository;

import com.nova.beautyimport.entity.BeautyImportBatch;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BeautyImportBatchRepository extends JpaRepository<BeautyImportBatch, Long> {
    List<BeautyImportBatch> findAllByOrderByCreatedAtDesc();
}
