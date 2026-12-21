package com.slecic.slecic_management.security.auth;

import java.time.LocalDateTime;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class LoginAttemptCleanup {

    private final LoginAttemptRepository attempts;

    public LoginAttemptCleanup(LoginAttemptRepository a) {
        attempts = a;
    }

    @Scheduled(cron = "0 17 * * * *")
    @Transactional
    public void removeExpired() {
        attempts.deleteByUpdatedAtBefore(LocalDateTime.now().minusDays(2));
    }
}
