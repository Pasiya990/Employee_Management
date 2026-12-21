package com.slecic.slecic_management.security.audit;

import jakarta.validation.constraints.*;
import org.springframework.data.domain.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1/security/audit-events")
public class SecurityAuditController {

    private final SecurityAuditRepository events;

    public SecurityAuditController(SecurityAuditRepository e) {
        events = e;
    }

    public record View(
        Long id,
        Long actorAccountId,
        Long subjectAccountId,
        Long subjectEmployeeId,
        String eventType,
        String details,
        java.time.LocalDateTime occurredAt
    ) {
        static View of(SecurityAuditEvent e) {
            return new View(
                e.id,
                e.actor == null ? null : e.actor.id,
                e.subjectAccount == null ? null : e.subjectAccount.id,
                e.subjectEmployee == null ? null : e.subjectEmployee.id,
                e.eventType,
                e.details,
                e.occurredAt
            );
        }
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AUDIT_VIEW')")
    public Page<View> list(
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size
    ) {
        return events
            .findAll(
                PageRequest.of(
                    page,
                    size,
                    Sort.by("occurredAt").descending().and(Sort.by("id").descending())
                )
            )
            .map(View::of);
    }
}
