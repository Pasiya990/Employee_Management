package com.slecic.slecic_management.security.auth;

import com.slecic.slecic_management.common.exception.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.mail.*;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {

    private final UserAccountRepository accounts;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final JavaMailSender mail;
    private final SecuritySettings settings;
    private final SessionRevocationService sessions;
    private final SecurityAuditService audit;

    public PasswordResetService(
        UserAccountRepository a,
        PasswordResetTokenRepository t,
        PasswordEncoder e,
        JavaMailSender m,
        SecuritySettings s,
        SessionRevocationService sessions,
        SecurityAuditService audit
    ) {
        accounts = a;
        tokens = t;
        encoder = e;
        mail = m;
        settings = s;
        this.sessions = sessions;
        this.audit = audit;
    }

    @Transactional
    public void request(String email) {
        if (!settings.isMailEnabled()) return;
        var account = accounts.findByEmailIgnoreCase(email.trim()).orElse(null);
        if (account == null || account.accountStatus != AccountStatus.ACTIVE) return;
        LocalDateTime now = LocalDateTime.now();
        if (tokens.countByAccountIdAndCreatedAtAfter(account.id, now.minusHours(1)) >= 3) return;
        tokens.findByAccountIdAndUsedAtIsNull(account.id).forEach(t -> t.usedAt = now);
        String raw = randomToken();
        PasswordResetToken token = new PasswordResetToken();
        token.account = account;
        token.tokenHash = hash(raw);
        token.expiresAt = now.plusMinutes(30);
        tokens.save(token);
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(settings.getMailFrom());
        message.setTo(account.email);
        message.setSubject("SLECIC password reset");
        message.setText(
            "Use this one-time link within 30 minutes: " +
                settings.getFrontendBaseUrl() +
                "/reset-password#token=" +
                raw
        );
        mail.send(message);
        audit.record("PASSWORD_RESET_REQUESTED", null, account.id, account.employee.id, null);
    }

    @Transactional
    public void reset(String raw, String password) {
        PasswordPolicy.validate(password);
        if (raw == null || raw.length() > 200) throw new InvalidOperation(
            "Reset request is invalid or expired"
        );
        PasswordResetToken t = tokens
            .lockUsable(hash(raw))
            .orElseThrow(() -> new InvalidOperation("Reset request is invalid or expired"));
        if (
            t.expiresAt.isBefore(LocalDateTime.now()) ||
            t.account.accountStatus != AccountStatus.ACTIVE
        ) throw new InvalidOperation("Reset request is invalid or expired");
        t.usedAt = LocalDateTime.now();
        t.account.passwordHash = encoder.encode(password);
        t.account.passwordChangedAt = LocalDateTime.now();
        tokens.save(t);
        accounts.save(t.account);
        sessions.revoke(new CurrentPrincipal(t.account, List.of(), Set.of()));
        audit.record("PASSWORD_RESET_COMPLETED", null, t.account.id, t.account.employee.id, null);
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
