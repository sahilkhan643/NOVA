package com.nova.social.controller;

import com.nova.social.dto.SocialMessageReportAdminResponse;
import com.nova.social.service.SocialShoppingService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/social/message-reports")
public class AdminSocialModerationController {
    private final SocialShoppingService social;

    public AdminSocialModerationController(SocialShoppingService social) { this.social = social; }

    @GetMapping
    public List<SocialMessageReportAdminResponse> pendingReports() {
        return social.pendingMessageReports();
    }

    @PostMapping("/{reportId}/{decision}")
    public SocialMessageReportAdminResponse moderate(@PathVariable Long reportId, @PathVariable String decision) {
        return social.moderateMessageReport(reportId, decision);
    }
}
