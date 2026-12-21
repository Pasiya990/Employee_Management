package com.slecic.slecic_management.security.auth;

import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {
    Optional<LoginAttempt> findByEmailKey(String emailKey);
    void deleteByEmailKey(String emailKey);
    long deleteByUpdatedAtBefore(LocalDateTime before);
}
