package com.nova.social.dto;

import com.nova.social.entity.SocialGroupMember;
import java.time.Instant;

public record SocialGroupMemberResponse(Long userId, String displayName, String role, Instant joinedAt) {
    public static SocialGroupMemberResponse from(SocialGroupMember member) {
        return new SocialGroupMemberResponse(member.getUser().getId(), member.getUser().getDisplayName(), member.getRole(), member.getJoinedAt());
    }
}
