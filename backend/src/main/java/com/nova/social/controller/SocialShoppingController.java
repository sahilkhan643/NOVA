package com.nova.social.controller;

import com.nova.social.dto.SharedProductRequest;
import com.nova.social.dto.SharedProductResponse;
import com.nova.social.dto.SocialGroupCreateRequest;
import com.nova.social.dto.SocialGroupDetailResponse;
import com.nova.social.dto.SocialGroupResponse;
import com.nova.social.dto.SocialInviteResponse;
import com.nova.social.dto.SocialInviteRequest;
import com.nova.social.dto.SocialMessageRequest;
import com.nova.social.dto.SocialMessageResponse;
import com.nova.social.dto.SocialMessageReportReceipt;
import com.nova.social.dto.SocialMessageReportRequest;
import com.nova.social.dto.SocialNotificationPreferenceRequest;
import com.nova.social.service.SocialShoppingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/social")
public class SocialShoppingController {
    private final SocialShoppingService social;

    public SocialShoppingController(SocialShoppingService social) { this.social = social; }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    public SocialGroupResponse createGroup(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SocialGroupCreateRequest request) {
        return social.createGroup(userId(jwt), request);
    }

    @GetMapping("/groups")
    public java.util.List<SocialGroupResponse> listGroups(@AuthenticationPrincipal Jwt jwt) {
        return social.listGroups(userId(jwt));
    }

    @GetMapping("/groups/{groupId}")
    public SocialGroupDetailResponse group(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId) {
        return social.getGroup(userId(jwt), groupId);
    }

    @org.springframework.web.bind.annotation.PatchMapping("/groups/{groupId}/notifications")
    public java.util.Map<String, Boolean> setNotifications(@AuthenticationPrincipal Jwt jwt,
                                                           @PathVariable Long groupId,
                                                           @Valid @RequestBody SocialNotificationPreferenceRequest request) {
        return java.util.Map.of("enabled", social.setNotificationPreference(userId(jwt), groupId, request.enabled()));
    }

    @PostMapping("/groups/{groupId}/invites")
    @ResponseStatus(HttpStatus.CREATED)
    public SocialInviteResponse invite(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId,
                                       @Valid @RequestBody SocialInviteRequest request) {
        return social.createInvite(userId(jwt), groupId, request.expiresInDays());
    }

    @DeleteMapping("/groups/{groupId}/invites/{inviteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeInvite(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId, @PathVariable Long inviteId) {
        social.revokeInvite(userId(jwt), groupId, inviteId);
    }

    @PostMapping("/invites/{token}/accept")
    public SocialGroupResponse acceptInvite(@AuthenticationPrincipal Jwt jwt, @PathVariable String token) {
        return social.acceptInvite(userId(jwt), token);
    }

    @PostMapping("/groups/{groupId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public SocialMessageResponse sendMessage(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId,
                                             @Valid @RequestBody SocialMessageRequest request) {
        return social.sendMessage(userId(jwt), groupId, request);
    }

    @PostMapping("/groups/{groupId}/messages/{messageId}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public SocialMessageReportReceipt reportMessage(@AuthenticationPrincipal Jwt jwt,
                                                    @PathVariable Long groupId,
                                                    @PathVariable Long messageId,
                                                    @Valid @RequestBody SocialMessageReportRequest request) {
        return social.reportMessage(userId(jwt), groupId, messageId, request);
    }

    @GetMapping("/blocks")
    public java.util.List<Long> blockedUsers(@AuthenticationPrincipal Jwt jwt) {
        return social.blockedUsers(userId(jwt));
    }

    @PostMapping("/blocks/{blockedUserId}")
    public java.util.List<Long> blockUser(@AuthenticationPrincipal Jwt jwt, @PathVariable Long blockedUserId) {
        return social.blockUser(userId(jwt), blockedUserId);
    }

    @DeleteMapping("/blocks/{blockedUserId}")
    public java.util.List<Long> unblockUser(@AuthenticationPrincipal Jwt jwt, @PathVariable Long blockedUserId) {
        return social.unblockUser(userId(jwt), blockedUserId);
    }

    @PostMapping("/groups/{groupId}/products")
    @ResponseStatus(HttpStatus.CREATED)
    public SharedProductResponse shareProduct(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId,
                                              @Valid @RequestBody SharedProductRequest request) {
        return social.shareProduct(userId(jwt), groupId, request);
    }

    @DeleteMapping("/groups/{groupId}/products/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeSharedProduct(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId, @PathVariable Long productId) {
        social.removeSharedProduct(userId(jwt), groupId, productId);
    }

    @DeleteMapping("/groups/{groupId}/members/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leaveGroup(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId) {
        social.leaveGroup(userId(jwt), groupId);
    }

    @DeleteMapping("/groups/{groupId}/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId, @PathVariable Long memberId) {
        social.removeMember(userId(jwt), groupId, memberId);
    }

    @DeleteMapping("/groups/{groupId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGroup(@AuthenticationPrincipal Jwt jwt, @PathVariable Long groupId) {
        social.deleteGroup(userId(jwt), groupId);
    }

    private Long userId(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
}
