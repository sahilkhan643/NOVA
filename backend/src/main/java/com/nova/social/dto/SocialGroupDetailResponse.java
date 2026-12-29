package com.nova.social.dto;

import java.util.List;

public record SocialGroupDetailResponse(SocialGroupResponse group, List<SocialGroupMemberResponse> members,
                                        List<SharedProductResponse> products, List<SocialMessageResponse> messages,
                                        boolean currentUserNotificationsEnabled,
                                        List<Long> currentUserBlockedUserIds) {}
