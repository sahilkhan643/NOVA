package com.nova.auth.dto;

import com.nova.auth.entity.UserAccount;
import com.nova.auth.entity.UserProfile;
import java.util.List;

public record ProfileResponse(Long id, String email, String displayName, String phone, String locale,
                              List<String> shoppingInterests) {
    public static ProfileResponse from(UserAccount user, UserProfile profile) {
        return new ProfileResponse(user.getId(), user.getEmail(), user.getDisplayName(),
                profile == null ? null : profile.getPhone(), profile == null ? "en-IN" : profile.getLocale(),
                profile == null ? List.of() : profile.getShoppingInterests());
    }
}
