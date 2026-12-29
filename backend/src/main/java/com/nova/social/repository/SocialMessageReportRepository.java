package com.nova.social.repository;

import com.nova.social.entity.SocialMessageReport;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialMessageReportRepository extends JpaRepository<SocialMessageReport, Long> {
    Optional<SocialMessageReport> findByMessage_IdAndReporter_Id(Long messageId, Long reporterId);
    List<SocialMessageReport> findTop100ByStatusOrderByCreatedAtAsc(String status);
}
