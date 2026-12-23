
package com.slecic.slecic_management.notification;

import com.slecic.slecic_management.security.account.UserAccountRepository;

import java.time.LocalDateTime;

import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final UserNotificationRepository notifications;
    private final UserAccountRepository accounts;

    public NotificationService(
        UserNotificationRepository notifications,
        UserAccountRepository accounts
    ) {
        this.notifications = notifications;
        this.accounts = accounts;
    }

    public record NotificationView(
        Long id,
        String notificationType,
        String title,
        String message,
        String resourceType,
        Long resourceId,
        LocalDateTime createdAt,
        LocalDateTime readAt
    ) {
        static NotificationView from(UserNotification notification) {
            return new NotificationView(
                notification.id,
                notification.notificationType,
                notification.title,
                notification.message,
                notification.resourceType,
                notification.resourceId,
                notification.createdAt,
                notification.readAt
            );
        }
    }

    @Transactional
    public UserNotification create(
        Long recipientAccountId,
        String notificationType,
        String title,
        String message,
        String resourceType,
        Long resourceId
    ) {
        if (recipientAccountId == null || recipientAccountId <= 0) {
            throw new IllegalArgumentException("Invalid recipient account");
        }

        if (notificationType == null || notificationType.isBlank()
            || notificationType.length() > 60) {
            throw new IllegalArgumentException("Invalid notification type");
        }

        if (title == null || title.isBlank() || title.length() > 150) {
            throw new IllegalArgumentException("Invalid notification title");
        }

        if (message == null || message.isBlank() || message.length() > 500) {
            throw new IllegalArgumentException("Invalid notification message");
        }

        if ((resourceType == null) != (resourceId == null)) {
            throw new IllegalArgumentException(
                "Resource type and ID must be supplied together"
            );
        }

        if (resourceType != null &&
            (resourceType.isBlank() || resourceType.length() > 50
                || resourceId <= 0)) {
            throw new IllegalArgumentException("Invalid resource reference");
        }

        UserNotification notification = new UserNotification();

        notification.recipient =
            accounts.getReferenceById(recipientAccountId);

        notification.notificationType = notificationType;
        notification.title = title;
        notification.message = message;
        notification.resourceType = resourceType;
        notification.resourceId = resourceId;

        return notifications.save(notification);
    }

    @Transactional(readOnly = true)
    public Page<NotificationView> list(
        Long recipientAccountId,
        Pageable pageable
    ) {
        return notifications
            .findAllByRecipientId(recipientAccountId, pageable)
            .map(NotificationView::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long recipientAccountId) {
        return notifications.countByRecipientIdAndReadAtIsNull(
            recipientAccountId
        );
    }

    @Transactional
    public NotificationView markAsRead(
        Long recipientAccountId,
        Long notificationId
    ) {
        UserNotification notification = notifications
            .findByIdAndRecipientId(notificationId, recipientAccountId)
            .orElseThrow(() -> new NotificationNotFoundException());

        if (notification.readAt == null) {
            notification.readAt = LocalDateTime.now();
        }

        return NotificationView.from(notification);
    }

    @Transactional
    public int markAllAsRead(Long recipientAccountId) {
        return notifications.markAllAsRead(
            recipientAccountId,
            LocalDateTime.now()
        );
    }
}

