package com.nova.auth.dto;

import com.nova.auth.entity.UserAccount;
import com.nova.auth.entity.UserProfile;
import java.time.Instant;
import java.util.List;

public record AdminUserResponse(Long id, String email, String displayName, String status,
                                List<String> roles, boolean emailVerified, String referralCode,
                                String phone, String locale, List<String> shoppingInterests,
                                Instant profileUpdatedAt, Instant createdAt, Instant lastLoginAt,
                                Instant lastLogoutAt) {
    public static AdminUserResponse from(UserAccount user, UserProfile profile) {
        return new AdminUserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getStatus(),
                user.getRoles().stream().map(role -> role.getName()).sorted().toList(), user.isEmailVerified(),
                user.getReferralCode(), profile == null ? null : profile.getPhone(),
                profile == null ? "en-IN" : profile.getLocale(),
                profile == null ? List.of() : profile.getShoppingInterests(),
                profile == null ? null : profile.getUpdatedAt(), user.getCreatedAt(), user.getLastLoginAt(),
                user.getLastLogoutAt());
    }
}
