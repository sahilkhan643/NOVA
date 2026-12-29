package com.nova.social.repository;

import com.nova.social.entity.SocialGroupMessage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialGroupMessageRepository extends JpaRepository<SocialGroupMessage, Long> {
    List<SocialGroupMessage> findTop100ByGroup_IdAndDeletedAtIsNullOrderByCreatedAtDesc(Long groupId);
    Optional<SocialGroupMessage> findByIdAndGroup_IdAndDeletedAtIsNull(Long messageId, Long groupId);
}
