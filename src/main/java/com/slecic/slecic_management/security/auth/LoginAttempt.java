package com.slecic.slecic_management.security.auth;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "login_attempts")
public class LoginAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "email_key", nullable = false, length = 64, unique = true)
    public String emailKey;

    @Column(name = "failed_attempts", nullable = false)
    public int failedAttempts;

    @Column(name = "window_started_at", nullable = false)
    public LocalDateTime windowStartedAt;

    @Column(name = "locked_until")
    public LocalDateTime lockedUntil;

    @Column(name = "updated_at", nullable = false)
    public LocalDateTime updatedAt;

    @PrePersist
    void create() {
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    void update() {
        updatedAt = LocalDateTime.now();
    }
}
