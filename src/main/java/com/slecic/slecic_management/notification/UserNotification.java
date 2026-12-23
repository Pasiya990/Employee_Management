
package com.slecic.slecic_management.notification;

import com.slecic.slecic_management.security.account.UserAccount;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_notifications")
public class UserNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_account_id", nullable = false)
    public UserAccount recipient;

    @Column(name = "notification_type", nullable = false, length = 60)
    public String notificationType;

    @Column(nullable = false, length = 150)
    public String title;

    @Column(nullable = false, length = 500)
    public String message;

    @Column(name = "resource_type", length = 50)
    public String resourceType;

    @Column(name = "resource_id")
    public Long resourceId;

    @Column(name = "created_at", nullable = false)
    public LocalDateTime createdAt;

    @Column(name = "read_at")
    public LocalDateTime readAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
