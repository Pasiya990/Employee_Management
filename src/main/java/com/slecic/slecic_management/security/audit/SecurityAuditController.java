
package com.slecic.slecic_management.security.audit;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import org.springframework.data.domain.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1/security/audit-events")
public class SecurityAuditController {

    private final SecurityAuditService audit;

    public SecurityAuditController(SecurityAuditService audit) {
        this.audit = audit;
    }

    public record View(
        Long id,
        Long actorAccountId,
        Long subjectAccountId,
        Long subjectEmployeeId,
        String eventType,
        String resourceType,
        Long resourceId,
        String details,
        LocalDateTime occurredAt
    ) {
        static View of(SecurityAuditEvent event) {
            return new View(
                event.id,
                event.actor == null ? null : event.actor.getId(),
                event.subjectAccount == null ? null : event.subjectAccount.getId(),
                event.subjectEmployee == null ? null : event.subjectEmployee.getId(),
                event.eventType,
                event.resourceType,
                event.resourceId,
                event.details,
                event.occurredAt
            );
        }
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AUDIT_VIEW')")
    public Page<View> list(
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size,

        @RequestParam(required = false)
        @Size(max = 100) String eventType,

        @RequestParam(required = false)
        @Positive Long actorAccountId,

        @RequestParam(required = false)
        @Positive Long subjectAccountId,

        @RequestParam(required = false)
        @Positive Long subjectEmployeeId,

        @RequestParam(required = false)
        @Size(max = 50) String resourceType,

        @RequestParam(required = false)
        @Positive Long resourceId,

        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
        LocalDateTime from,

        @RequestParam(required = false)
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
        LocalDateTime to
    ) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException(
                "'from' must not be after 'to'"
            );
        }

        Pageable pageable = PageRequest.of(
            page,
            size,
            Sort.by("occurredAt").descending()
                .and(Sort.by("id").descending())
        );

        return audit.search(
            eventType,
            actorAccountId,
            subjectAccountId,
            subjectEmployeeId,
            resourceType,
            resourceId,
            from,
            to,
            pageable
        ).map(View::of);
    }
}
