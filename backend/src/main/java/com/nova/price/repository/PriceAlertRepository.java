package com.nova.price.repository;

import com.nova.price.entity.PriceAlert;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceAlertRepository extends JpaRepository<PriceAlert, Long> {
    List<PriceAlert> findAllByUser_IdOrderByCreatedAtDesc(Long userId);
    List<PriceAlert> findByProduct_IdAndActiveTrueAndCurrency(Long productId, String currency);
    Optional<PriceAlert> findByIdAndUser_Id(Long id, Long userId);
}
