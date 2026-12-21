
package com.slecic.slecic_management.security.audit;

import com.slecic.slecic_management.employee.EmployeeRepository;
import com.slecic.slecic_management.security.account.UserAccountRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SecurityAuditService {

    private final SecurityAuditRepository events;
    private final UserAccountRepository accounts;
    private final EmployeeRepository employees;

    public SecurityAuditService(
        SecurityAuditRepository events,
        UserAccountRepository accounts,
        EmployeeRepository employees
    ) {
        this.events = events;
        this.accounts = accounts;
        this.employees = employees;
    }

    @Transactional
    public void record(
        String type,
        Long actorId,
        Long subjectAccountId,
        Long subjectEmployeeId,
        String details
    ) {
        record(type, actorId, subjectAccountId, subjectEmployeeId,
            null, null, details);
    }

    @Transactional
    public void record(
        String type,
        Long actorId,
        Long subjectAccountId,
        Long subjectEmployeeId,
        String resourceType,
        Long resourceId,
        String details
    ) {
        if (type == null || type.isBlank() || type.length() > 100) {
            throw new IllegalArgumentException("Invalid audit event type");
        }

        if (resourceType != null &&
            (resourceType.isBlank() || resourceType.length() > 50)) {
            throw new IllegalArgumentException("Invalid audit resource type");
        }

        if ((resourceType == null) != (resourceId == null)) {
            throw new IllegalArgumentException(
                "Resource type and resource ID must be supplied together"
            );
        }

        SecurityAuditEvent event = new SecurityAuditEvent();

        if (actorId != null) {
            event.actor = accounts.getReferenceById(actorId);
        }

        if (subjectAccountId != null) {
            event.subjectAccount = accounts.getReferenceById(subjectAccountId);
        }

        if (subjectEmployeeId != null) {
            event.subjectEmployee = employees.getReferenceById(subjectEmployeeId);
        }

        event.eventType = type;
        event.resourceType = resourceType;
        event.resourceId = resourceId;
        event.details = details == null || details.length() <= 500
            ? details
            : details.substring(0, 500);

        events.save(event);
    }

    @Transactional(readOnly = true)
    public Page<SecurityAuditEvent> search(
        String eventType,
        Long actorAccountId,
        Long subjectAccountId,
        Long subjectEmployeeId,
        String resourceType,
        Long resourceId,
        LocalDateTime from,
        LocalDateTime to,
        Pageable pageable
    ) {
        Specification<SecurityAuditEvent> specification = (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates =
                new ArrayList<>();

            if (eventType != null && !eventType.isBlank()) {
                predicates.add(cb.equal(root.get("eventType"), eventType));
            }

            if (actorAccountId != null) {
                predicates.add(cb.equal(
                    root.get("actor").get("id"), actorAccountId));
            }

            if (subjectAccountId != null) {
                predicates.add(cb.equal(
                    root.get("subjectAccount").get("id"), subjectAccountId));
            }

            if (subjectEmployeeId != null) {
                predicates.add(cb.equal(
                    root.get("subjectEmployee").get("id"), subjectEmployeeId));
            }

            if (resourceType != null && !resourceType.isBlank()) {
                predicates.add(cb.equal(root.get("resourceType"), resourceType));
            }

            if (resourceId != null) {
                predicates.add(cb.equal(root.get("resourceId"), resourceId));
            }

            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(
                    root.get("occurredAt"), from));
            }

            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(
                    root.get("occurredAt"), to));
            }

            return cb.and(predicates.toArray(
                new jakarta.persistence.criteria.Predicate[0]));
        };

        return events.findAll(specification, pageable);
    }
}
