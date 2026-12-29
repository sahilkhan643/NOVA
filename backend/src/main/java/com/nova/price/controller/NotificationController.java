package com.nova.price.controller;

import com.nova.price.dto.NotificationResponse;
import com.nova.notifications.service.NotificationService;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationService notifications;
    public NotificationController(NotificationService notifications) { this.notifications = notifications; }

    @GetMapping
    public List<NotificationResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return notifications.list(userId(jwt));
    }

    @PatchMapping("/{notificationId}/read")
    public NotificationResponse read(@AuthenticationPrincipal Jwt jwt, @PathVariable Long notificationId) {
        return notifications.read(userId(jwt), notificationId);
    }

    @PatchMapping("/read-all")
    public Map<String, Integer> readAll(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("updated", notifications.readAll(userId(jwt)));
    }

    private long userId(Jwt jwt) { return Long.parseLong(jwt.getSubject()); }
}
