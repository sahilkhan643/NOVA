package com.nova.auth.service;

import com.nova.auth.dto.AdminUserResponse;
import com.nova.auth.entity.UserAccount;
import com.nova.auth.repository.RoleRepository;
import com.nova.auth.repository.RefreshTokenRepository;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.auth.repository.UserProfileRepository;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class UserAdministrationService {
    private final UserAccountRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final RoleRepository roles;
    private final UserProfileRepository profiles;

    public UserAdministrationService(UserAccountRepository users, RefreshTokenRepository refreshTokens,
                                     RoleRepository roles, UserProfileRepository profiles) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.roles = roles;
        this.profiles = profiles;
    }

    @Transactional(readOnly = true)
    public List<AdminUserResponse> list() {
        var accounts = users.findTop200ByOrderByCreatedAtDesc();
        if (accounts.isEmpty()) return List.of();
        var profilesByUserId = profiles.findAllByUser_IdIn(accounts.stream().map(UserAccount::getId).toList())
                .stream().collect(Collectors.toMap(profile -> profile.getUserId(), Function.identity()));
        return accounts.stream().map(user -> AdminUserResponse.from(user, profilesByUserId.get(user.getId()))).toList();
    }

    private AdminUserResponse response(UserAccount user) {
        return AdminUserResponse.from(user, profiles.findByUser_Id(user.getId()).orElse(null));
    }

    public AdminUserResponse setStatus(Long userId, Long administratorId, String requestedStatus) {
        if (userId.equals(administratorId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Administrators cannot change their own account status");
        }
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        String next = requestedStatus == null ? "" : requestedStatus.strip().toUpperCase();
        if (!next.equals("ACTIVE") && !next.equals("SUSPENDED")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be ACTIVE or SUSPENDED");
        }
        if (user.getStatus().equals(next)) return response(user);
        boolean admin = user.getRoles().stream().anyMatch(role -> role.getName().equals("ADMIN"));
        if (admin && next.equals("SUSPENDED")) {
            users.lockActiveAdministrators();
            if (users.countActiveAdministrators() <= 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "The final active administrator cannot be suspended");
            }
        }
        user.setStatus(next);
        user.invalidateSessions();
        refreshTokens.findAllByUser_IdAndRevokedAtIsNull(userId).forEach(token -> token.revoke(null));
        return response(user);
    }

    public AdminUserResponse setAdministratorRole(Long userId, Long administratorId, Boolean makeAdministrator) {
        if (userId.equals(administratorId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Administrators cannot change their own role");
        }
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        var adminRole = roles.findByName("ADMIN")
                .orElseThrow(() -> new IllegalStateException("ADMIN role is missing from the database"));
        boolean currentlyAdministrator = user.getRoles().stream().anyMatch(role -> role.getName().equals("ADMIN"));
        if (currentlyAdministrator == makeAdministrator) return response(user);
        if (!makeAdministrator && user.getStatus().equals("ACTIVE")) {
            users.lockActiveAdministrators();
            if (users.countActiveAdministrators() <= 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "The final active administrator cannot be demoted");
            }
        }
        if (makeAdministrator) user.getRoles().add(adminRole);
        else user.getRoles().removeIf(role -> role.getName().equals("ADMIN"));
        user.invalidateSessions();
        refreshTokens.findAllByUser_IdAndRevokedAtIsNull(userId).forEach(token -> token.revoke(null));
        return response(user);
    }
}
