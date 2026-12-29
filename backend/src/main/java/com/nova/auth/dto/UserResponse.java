package com.nova.auth.dto;

import com.nova.auth.entity.UserAccount;
import java.util.List;

public record UserResponse(Long id, String email, String displayName, List<String> roles,
                           boolean emailVerified, String referralCode) {
    public static UserResponse from(UserAccount user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(),
                user.getRoles().stream().map(role -> role.getName()).sorted().toList(),
                user.isEmailVerified(), user.getReferralCode());
    }
}
