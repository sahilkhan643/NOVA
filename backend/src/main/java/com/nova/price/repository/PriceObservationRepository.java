package com.nova.price.repository;

import com.nova.price.entity.PriceObservation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceObservationRepository extends JpaRepository<PriceObservation, Long> {
    List<PriceObservation> findTop100ByProduct_IdOrderByObservedAtDesc(Long productId);
}
