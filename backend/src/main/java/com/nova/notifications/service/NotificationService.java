package com.nova.notifications.service;

import com.nova.auth.entity.UserAccount;
import com.nova.price.dto.NotificationResponse;
import com.nova.price.entity.UserNotification;
import com.nova.price.repository.NotificationRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class NotificationService {
    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) { this.notifications = notifications; }

    public void publish(UserAccount user, String type, String title, String body) {
        notifications.save(new UserNotification(user, type, title, body));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(Long userId) {
        return notifications.findTop100ByUser_IdOrderByCreatedAtDesc(userId).stream()
                .map(NotificationResponse::from).toList();
    }

    public NotificationResponse read(Long userId, Long notificationId) {
        UserNotification notification = notifications.findByIdAndUser_Id(notificationId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        notification.markRead();
        return NotificationResponse.from(notification);
    }

    public int readAll(Long userId) {
        List<UserNotification> unread = notifications.findTop100ByUser_IdOrderByCreatedAtDesc(userId).stream()
                .filter(item -> item.getReadAt() == null).toList();
        unread.forEach(UserNotification::markRead);
        return unread.size();
    }
}
