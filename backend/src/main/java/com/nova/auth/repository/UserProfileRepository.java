package com.nova.auth.repository;

import com.nova.auth.entity.UserProfile;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {
    Optional<UserProfile> findByUser_Id(Long userId);
    List<UserProfile> findAllByUser_IdIn(Collection<Long> userIds);
}
