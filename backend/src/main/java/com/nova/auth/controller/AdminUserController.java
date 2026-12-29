package com.nova.auth.controller;

import com.nova.auth.dto.AdminUserResponse;
import com.nova.auth.dto.AdminUserStatusRequest;
import com.nova.auth.dto.AdminUserRoleRequest;
import com.nova.auth.service.UserAdministrationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {
    private final UserAdministrationService users;

    public AdminUserController(UserAdministrationService users) { this.users = users; }

    @GetMapping
    public List<AdminUserResponse> list() { return users.list(); }

    @PatchMapping("/{userId}/status")
    public AdminUserResponse setStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable Long userId,
                                       @Valid @RequestBody AdminUserStatusRequest request) {
        return users.setStatus(userId, Long.parseLong(jwt.getSubject()), request.status());
    }

    @PatchMapping("/{userId}/role")
    public AdminUserResponse setAdministratorRole(@AuthenticationPrincipal Jwt jwt, @PathVariable Long userId,
                                                   @Valid @RequestBody AdminUserRoleRequest request) {
        return users.setAdministratorRole(userId, Long.parseLong(jwt.getSubject()), request.admin());
    }
}
