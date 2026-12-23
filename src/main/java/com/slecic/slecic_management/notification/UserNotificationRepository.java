
package com.slecic.slecic_management.notification;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface UserNotificationRepository
    extends JpaRepository<UserNotification, Long> {

    Page<UserNotification> findAllByRecipientId(
        Long recipientId,
        Pageable pageable
    );

    long countByRecipientIdAndReadAtIsNull(Long recipientId);

    Optional<UserNotification> findByIdAndRecipientId(
        Long id,
        Long recipientId
    );

    @Modifying
    @Query("""
        UPDATE UserNotification n
        SET n.readAt = :readAt
        WHERE n.recipient.id = :recipientId
          AND n.readAt IS NULL
    """)
    int markAllAsRead(
        @Param("recipientId") Long recipientId,
        @Param("readAt") LocalDateTime readAt
    );
}
