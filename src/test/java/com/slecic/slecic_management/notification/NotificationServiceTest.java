package com.slecic.slecic_management.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.slecic.slecic_management.security.account.UserAccount;
import com.slecic.slecic_management.security.account.UserAccountRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock UserNotificationRepository notifications;
    @Mock UserAccountRepository accounts;

    private NotificationService service;
    private UserAccount recipient;

    @BeforeEach
    void setUp() {
        service = new NotificationService(notifications, accounts);
        recipient = new UserAccount();
        recipient.id = 17L;
    }

    @Test
    void createsNotificationForRecipient() {
        when(accounts.getReferenceById(17L)).thenReturn(recipient);
        when(notifications.save(any())).thenAnswer(call -> call.getArgument(0));

        UserNotification created = service.create(
            17L, "TASK_ASSIGNED", "New task", "You have a task", "TASK", 42L
        );

        assertSame(recipient, created.recipient);
        assertEquals("TASK_ASSIGNED", created.notificationType);
        assertEquals("New task", created.title);
        assertEquals("You have a task", created.message);
        assertEquals("TASK", created.resourceType);
        assertEquals(42L, created.resourceId);
        verify(notifications).save(created);
    }

    @Test
    void rejectsInvalidRecipientAccountId() {
        assertThrows(IllegalArgumentException.class, () -> service.create(
            null, "TYPE", "title", "message", null, null
        ));
        assertThrows(IllegalArgumentException.class, () -> service.create(
            0L, "TYPE", "title", "message", null, null
        ));
        verifyNoInteractions(notifications);
    }

    @Test
    void rejectsInvalidNotificationType() {
        assertInvalidCreation(null, "title", "message", null, null);
        assertInvalidCreation(" ", "title", "message", null, null);
        assertInvalidCreation("x".repeat(61), "title", "message", null, null);
    }

    @Test
    void rejectsInvalidTitleAndMessage() {
        assertInvalidCreation("TYPE", null, "message", null, null);
        assertInvalidCreation("TYPE", " ", "message", null, null);
        assertInvalidCreation("TYPE", "x".repeat(151), "message", null, null);
        assertInvalidCreation("TYPE", "title", null, null, null);
        assertInvalidCreation("TYPE", "title", " ", null, null);
        assertInvalidCreation("TYPE", "title", "x".repeat(501), null, null);
    }

    @Test
    void rejectsInvalidResourceReferences() {
        assertInvalidCreation("TYPE", "title", "message", "TASK", null);
        assertInvalidCreation("TYPE", "title", "message", null, 4L);
        assertInvalidCreation("TYPE", "title", "message", " ", 4L);
        assertInvalidCreation("TYPE", "title", "message", "x".repeat(51), 4L);
        assertInvalidCreation("TYPE", "title", "message", "TASK", 0L);
    }

    @Test
    void listsAndCountsOnlyRequestedRecipient() {
        var pageable = PageRequest.of(0, 10);
        UserNotification item = notification(17L);
        when(notifications.findAllByRecipientId(17L, pageable))
            .thenReturn(new PageImpl<>(java.util.List.of(item), pageable, 1));
        when(notifications.countByRecipientIdAndReadAtIsNull(17L)).thenReturn(3L);

        var page = service.list(17L, pageable);

        assertEquals(1, page.getTotalElements());
        assertEquals(item.id, page.getContent().getFirst().id());
        assertEquals(3L, service.unreadCount(17L));
        verify(notifications).findAllByRecipientId(17L, pageable);
        verify(notifications).countByRecipientIdAndReadAtIsNull(17L);
    }

    @Test
    void marksUnreadNotificationAsReadAndKeepsOriginalTimestampWhenRepeated() {
        UserNotification item = notification(17L);
        when(notifications.findByIdAndRecipientId(5L, 17L))
            .thenReturn(Optional.of(item));

        var first = service.markAsRead(17L, 5L);
        LocalDateTime originalReadAt = first.readAt();
        var second = service.markAsRead(17L, 5L);

        assertNotNull(originalReadAt);
        assertEquals(originalReadAt, second.readAt());
        verify(notifications, times(2)).findByIdAndRecipientId(5L, 17L);
    }

    @Test
    void refusesToAccessNotificationOwnedByAnotherRecipient() {
        when(notifications.findByIdAndRecipientId(5L, 17L))
            .thenReturn(Optional.empty());

        assertThrows(
            NotificationNotFoundException.class,
            () -> service.markAsRead(17L, 5L)
        );
        verify(notifications).findByIdAndRecipientId(5L, 17L);
    }

    @Test
    void marksAllNotificationsReadOnlyForRequestedRecipient() {
        when(notifications.markAllAsRead(eq(17L), any())).thenReturn(2);

        assertEquals(2, service.markAllAsRead(17L));

        verify(notifications).markAllAsRead(eq(17L), any());
    }

    private void assertInvalidCreation(
        String type, String title, String message, String resourceType,
        Long resourceId
    ) {
        assertThrows(IllegalArgumentException.class, () -> service.create(
            17L, type, title, message, resourceType, resourceId
        ));
        verify(notifications, never()).save(any());
    }

    private UserNotification notification(Long recipientId) {
        UserNotification item = new UserNotification();
        item.id = 5L;
        item.recipient = new UserAccount();
        item.recipient.id = recipientId;
        item.notificationType = "TASK_ASSIGNED";
        item.title = "New task";
        item.message = "You have a task";
        item.createdAt = LocalDateTime.now();
        return item;
    }
}
