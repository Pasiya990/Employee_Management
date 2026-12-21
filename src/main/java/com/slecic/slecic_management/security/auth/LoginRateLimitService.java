package com.slecic.slecic_management.security.auth;

import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginRateLimitService {

    private final LoginAttemptRepository repo;
    private static final int MAX = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15),
        LOCK = Duration.ofMinutes(15);

    public LoginRateLimitService(LoginAttemptRepository repo) {
        this.repo = repo;
    }

    public synchronized boolean isBlocked(String email, String remoteAddress) {
        var row = repo.findByEmailKey(EmailKey.of(email + "|" + remoteAddress)).orElse(null);
        return (
            row != null && row.lockedUntil != null && row.lockedUntil.isAfter(LocalDateTime.now())
        );
    }

    @Transactional
    public synchronized void failed(String email, String remoteAddress) {
        LocalDateTime now = LocalDateTime.now();
        String key = EmailKey.of(email + "|" + remoteAddress);
        LoginAttempt a = repo.findByEmailKey(key).orElseGet(() -> {
            LoginAttempt n = new LoginAttempt();
            n.emailKey = key;
            n.failedAttempts = 0;
            n.windowStartedAt = now;
            return n;
        });
        if (a.windowStartedAt.plus(WINDOW).isBefore(now)) {
            a.failedAttempts = 0;
            a.windowStartedAt = now;
            a.lockedUntil = null;
        }
        a.failedAttempts++;
        if (a.failedAttempts >= MAX) a.lockedUntil = now.plus(LOCK);
        repo.save(a);
    }

    @Transactional
    public synchronized void succeeded(String email, String remoteAddress) {
        repo.deleteByEmailKey(EmailKey.of(email + "|" + remoteAddress));
    }
}
