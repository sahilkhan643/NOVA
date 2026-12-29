package com.nova.price.dto;

import com.nova.price.entity.UserNotification;
import java.time.Instant;

public record NotificationResponse(Long id, String type, String title, String body, Instant readAt, Instant createdAt) {
    public static NotificationResponse from(UserNotification notification) {
        return new NotificationResponse(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getBody(), notification.getReadAt(), notification.getCreatedAt());
    }
}
