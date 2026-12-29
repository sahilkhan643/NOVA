package com.nova.rewards.controller;

import com.nova.rewards.dto.ReferralSummaryResponse;
import com.nova.rewards.service.ReferralService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/referrals")
public class ReferralController {
    private final ReferralService referrals;
    public ReferralController(ReferralService referrals) { this.referrals = referrals; }

    @GetMapping("/me")
    public ReferralSummaryResponse summary(@AuthenticationPrincipal Jwt jwt) {
        return referrals.summary(Long.parseLong(jwt.getSubject()));
    }
}
