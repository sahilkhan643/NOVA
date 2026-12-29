package com.nova.social.repository;

import com.nova.social.entity.SocialGroupMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialGroupMemberRepository extends JpaRepository<SocialGroupMember, Long> {
    boolean existsByGroup_IdAndUser_Id(Long groupId, Long userId);
    Optional<SocialGroupMember> findByGroup_IdAndUser_Id(Long groupId, Long userId);
    List<SocialGroupMember> findAllByGroup_IdOrderByJoinedAtAsc(Long groupId);
    List<SocialGroupMember> findAllByUser_IdOrderByJoinedAtDesc(Long userId);
    long countByGroup_Id(Long groupId);
}
