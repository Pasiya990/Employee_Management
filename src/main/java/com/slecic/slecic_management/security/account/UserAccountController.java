package com.slecic.slecic_management.security.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.data.domain.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1/user-accounts")
public class UserAccountController {

    private final UserAccountService service;
    private final com.slecic.slecic_management.security.auth.PasswordResetService resets;

    public UserAccountController(
        UserAccountService s,
        com.slecic.slecic_management.security.auth.PasswordResetService r
    ) {
        service = s;
        resets = r;
    }

    public record Create(
        @NotNull Long employeeId,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 12, max = 128) String initialPassword
    ) {}

    public record Status(@NotNull AccountStatus status) {}

    @GetMapping
    @PreAuthorize("hasAuthority('USER_ACCOUNT_VIEW') and hasRole('SYSTEM_ADMIN')")
    public Page<UserAccountService.View> list(
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return service.list(PageRequest.of(page, size, Sort.by("email").ascending()));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_ACCOUNT_VIEW') and hasRole('SYSTEM_ADMIN')")
    public UserAccountService.View get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USER_ACCOUNT_CREATE') and hasRole('SYSTEM_ADMIN')")
    public org.springframework.http.ResponseEntity<UserAccountService.View> create(
        @Valid @RequestBody Create b
    ) {
        return org.springframework.http.ResponseEntity.status(201).body(
            service.create(b.employeeId(), b.email(), b.initialPassword())
        );
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('USER_ACCOUNT_DISABLE') and hasRole('SYSTEM_ADMIN')")
    public UserAccountService.View status(@PathVariable Long id, @Valid @RequestBody Status b) {
        return service.status(id, b.status());
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('USER_ACCOUNT_RESET_PASSWORD') and hasRole('SYSTEM_ADMIN')")
    public org.springframework.http.ResponseEntity<?> reset(@PathVariable Long id) {
        var a = service.get(id);
        resets.request(a.email());
        return org.springframework.http.ResponseEntity.accepted().body(
            java.util.Map.of("message", "If eligible, password reset instructions have been sent")
        );
    }
}
