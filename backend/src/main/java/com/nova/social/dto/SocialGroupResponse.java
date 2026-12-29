package com.nova.social.dto;

import com.nova.social.entity.SocialGroup;
import java.time.Instant;

public record SocialGroupResponse(Long id, String name, Long ownerUserId, boolean currentUserOwner,
                                  long memberCount, Instant createdAt) {
    public static SocialGroupResponse from(SocialGroup group, boolean owner, long memberCount) {
        return new SocialGroupResponse(group.getId(), group.getName(), group.getOwner().getId(), owner, memberCount, group.getCreatedAt());
    }
}
