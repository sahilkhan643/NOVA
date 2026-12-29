package com.nova.rewards.controller;

import com.nova.rewards.dto.RewardsResponse;
import com.nova.rewards.service.RewardsService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rewards")
public class RewardsController {
    private final RewardsService rewards;

    public RewardsController(RewardsService rewards) { this.rewards = rewards; }

    @GetMapping
    public RewardsResponse get(@AuthenticationPrincipal Jwt jwt) {
        return rewards.get(Long.parseLong(jwt.getSubject()));
    }
}
