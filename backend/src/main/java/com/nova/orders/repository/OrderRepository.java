package com.nova.orders.repository;

import com.nova.orders.entity.CustomerOrder;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id and o.user.id = :userId")
    Optional<CustomerOrder> findOwnedForUpdate(@Param("id") Long id, @Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    Optional<CustomerOrder> findForUpdate(@Param("id") Long id);

    Optional<CustomerOrder> findByUser_IdAndIdempotencyKey(Long userId, String idempotencyKey);
    List<CustomerOrder> findAllByUser_IdOrderByCreatedAtDesc(Long userId);
    Optional<CustomerOrder> findByIdAndUser_Id(Long id, Long userId);
    List<CustomerOrder> findTop200ByOrderByCreatedAtDesc();
    long countByUser_IdAndStatus(Long userId, String status);
    long countByStatus(String status);
}
