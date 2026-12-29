package com.nova.auth.controller;

import com.nova.auth.dto.ProfileResponse;
import com.nova.auth.dto.ProfileUpdateRequest;
import com.nova.auth.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me/profile")
public class ProfileController {
    private final ProfileService profiles;
    public ProfileController(ProfileService profiles) { this.profiles = profiles; }

    @GetMapping
    public ProfileResponse get(@AuthenticationPrincipal Jwt jwt) { return profiles.get(userId(jwt)); }

    @PatchMapping
    public ProfileResponse update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileUpdateRequest request) {
        return profiles.update(userId(jwt), request);
    }

    private long userId(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
}
