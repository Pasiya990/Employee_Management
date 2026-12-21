package com.slecic.slecic_management.security.auth;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        "select t from PasswordResetToken t join fetch t.account where t.tokenHash=:hash and t.usedAt is null"
    )
    Optional<PasswordResetToken> lockUsable(@Param("hash") String hash);

    long countByAccountIdAndCreatedAtAfter(Long accountId, LocalDateTime after);
    List<PasswordResetToken> findByAccountIdAndUsedAtIsNull(Long accountId);
}
