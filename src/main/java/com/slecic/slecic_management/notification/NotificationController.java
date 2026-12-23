
package com.slecic.slecic_management.notification;

import com.slecic.slecic_management.security.account.UserAccount;
import com.slecic.slecic_management.security.account.UserAccountRepository;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.util.Map;

import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Validated
@RequestMapping("/api/v1/notifications")
@PreAuthorize("isAuthenticated()")
public class NotificationController {

    private final NotificationService notifications;
    private final UserAccountRepository accounts;

    public NotificationController(
        NotificationService notifications,
        UserAccountRepository accounts
    ) {
        this.notifications = notifications;
        this.accounts = accounts;
    }

    private UserAccount currentAccount(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        return accounts.findByEmailIgnoreCase(authentication.getName())
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.UNAUTHORIZED
            ));
    }

    @GetMapping
    public Page<NotificationService.NotificationView> list(
        Authentication authentication,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        UserAccount account = currentAccount(authentication);

        Pageable pageable = PageRequest.of(
            page,
            size,
            Sort.by("createdAt").descending()
                .and(Sort.by("id").descending())
        );

        return notifications.list(account.id, pageable);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(
        Authentication authentication
    ) {
        UserAccount account = currentAccount(authentication);

        return Map.of(
            "unreadCount",
            notifications.unreadCount(account.id)
        );
    }

    @PatchMapping("/{id}/read")
    public NotificationService.NotificationView markAsRead(
        Authentication authentication,
        @PathVariable @Min(1) Long id
    ) {
        UserAccount account = currentAccount(authentication);

        return notifications.markAsRead(account.id, id);
    }

    @PatchMapping("/read-all")
    public Map<String, Integer> markAllAsRead(
        Authentication authentication
    ) {
        UserAccount account = currentAccount(authentication);

        return Map.of(
            "updatedCount",
            notifications.markAllAsRead(account.id)
        );
    }
}
