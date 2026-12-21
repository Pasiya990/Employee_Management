package com.slecic.slecic_management.security.auth;

import com.slecic.slecic_management.security.account.UserAccountService;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.*;
import org.springframework.security.core.context.*;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.*;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthenticationManager manager;
    private final SecurityContextRepository contexts;
    private final SessionRegistry sessions;
    private final LoginRateLimitService limits;
    private final UserAccountService accounts;
    private final PasswordResetService resets;
    private final CurrentUserService current;
    private final MeService me;
    private final SecurityAuditService audit;

    public AuthController(
        AuthenticationManager a,
        SecurityContextRepository c,
        SessionRegistry s,
        LoginRateLimitService l,
        UserAccountService u,
        PasswordResetService r,
        CurrentUserService current,
        MeService me,
        SecurityAuditService audit
    ) {
        manager = a;
        contexts = c;
        sessions = s;
        limits = l;
        accounts = u;
        resets = r;
        this.current = current;
        this.me = me;
        this.audit = audit;
    }

    public record Login(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 128) String password
    ) {}

    public record PasswordChange(
        @NotBlank @Size(max = 128) String currentPassword,
        @NotBlank @Size(min = 12, max = 128) String newPassword
    ) {}

    public record Forgot(@NotBlank @Email @Size(max = 255) String email) {}

    public record Reset(
        @NotBlank String token,
        @NotBlank @Size(min = 12, max = 128) String newPassword
    ) {}

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(
        @Valid @RequestBody Login body,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        String remote = request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
        if (limits.isBlocked(body.email(), remote)) return ResponseEntity.status(429).body(
            Map.of("error", "Invalid email or password")
        );
        try {
            Authentication auth = manager.authenticate(
                new UsernamePasswordAuthenticationToken(body.email().trim(), body.password())
            );
            CurrentPrincipal p = (CurrentPrincipal) auth.getPrincipal();
            limits.succeeded(body.email(), remote);
            accounts.recordLogin(p.email());
            audit.record("LOGIN_SUCCESS", p.accountId(), p.accountId(), p.employeeId(), null);
            request.getSession(true);
            request.changeSessionId();
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);
            contexts.saveContext(context, request, response);
            sessions.registerNewSession(request.getSession().getId(), p);
            return ResponseEntity.ok(me.me());
        } catch (AuthenticationException ex) {
            limits.failed(body.email(), remote);
            audit.record(
                "LOGIN_FAILURE",
                null,
                null,
                null,
                "email_key=" + EmailKey.of(body.email())
            );
            return ResponseEntity.status(401).body(Map.of("error", "Invalid email or password"));
        }
    }

    @GetMapping("/me")
    public MeService.CurrentProfile me() {
        return me.me();
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> change(
        @Valid @RequestBody PasswordChange body,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        CurrentPrincipal p = current.require();
        accounts.changePassword(p, body.currentPassword(), body.newPassword());
        audit.record("PASSWORD_CHANGED", p.accountId(), p.accountId(), p.employeeId(), null);
        new SecurityContextLogoutHandler().logout(
            request,
            response,
            SecurityContextHolder.getContext().getAuthentication()
        );
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgot(@Valid @RequestBody Forgot body) {
        try {
            resets.request(body.email());
        } catch (RuntimeException ignored) {
            /* Generic response prevents account or mail delivery state disclosure. */
        }
        return ResponseEntity.accepted().body(
            Map.of(
                "message",
                "If the address is eligible, password reset instructions will be sent"
            )
        );
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> reset(@Valid @RequestBody Reset body) {
        resets.reset(body.token(), body.newPassword());
        return ResponseEntity.noContent().build();
    }
}
