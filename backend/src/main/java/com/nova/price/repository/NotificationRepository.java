package com.nova.price.repository;

import com.nova.price.entity.UserNotification;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<UserNotification, Long> {
    List<UserNotification> findTop100ByUser_IdOrderByCreatedAtDesc(Long userId);
    Optional<UserNotification> findByIdAndUser_Id(Long id, Long userId);
}
