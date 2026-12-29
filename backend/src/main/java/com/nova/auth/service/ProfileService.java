package com.nova.auth.service;

import com.nova.auth.dto.ProfileResponse;
import com.nova.auth.dto.ProfileUpdateRequest;
import com.nova.auth.entity.UserProfile;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.auth.repository.UserProfileRepository;
import com.nova.catalog.repository.CategoryRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class ProfileService {
    private final UserAccountRepository users;
    private final UserProfileRepository profiles;
    private final CategoryRepository categories;

    public ProfileService(UserAccountRepository users, UserProfileRepository profiles, CategoryRepository categories) {
        this.users = users; this.profiles = profiles; this.categories = categories;
    }

    @Transactional(readOnly = true)
    public ProfileResponse get(Long userId) {
        var user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
        return ProfileResponse.from(user, profiles.findByUser_Id(userId).orElse(null));
    }

    public ProfileResponse update(Long userId, ProfileUpdateRequest request) {
        var user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable"));
        user.setDisplayName(request.displayName());
        UserProfile profile = profiles.findByUser_Id(userId).orElseGet(() -> profiles.save(new UserProfile(user)));
        var validCategories = categories.findAllByActiveTrueOrderByNameAsc().stream()
                .map(category -> category.getSlug().toLowerCase(Locale.ROOT)).toList();
        List<String> interests = request.shoppingInterests() == null ? List.of() : request.shoppingInterests().stream()
                .filter(value -> value != null && !value.isBlank()).map(value -> value.strip().toLowerCase(Locale.ROOT))
                .filter(validCategories::contains).distinct().limit(6).toList();
        profile.update(request.phone(), request.locale(), interests);
        return ProfileResponse.from(user, profile);
    }
}
