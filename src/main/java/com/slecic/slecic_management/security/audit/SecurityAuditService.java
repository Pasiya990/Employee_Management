package com.slecic.slecic_management.security.audit;

import com.slecic.slecic_management.employee.EmployeeRepository;
import com.slecic.slecic_management.security.account.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class SecurityAuditService {

    private final SecurityAuditRepository events;
    private final UserAccountRepository accounts;
    private final EmployeeRepository employees;

    public SecurityAuditService(
        SecurityAuditRepository e,
        UserAccountRepository a,
        EmployeeRepository p
    ) {
        events = e;
        accounts = a;
        employees = p;
    }

    @Transactional
    public void record(
        String type,
        Long actorId,
        Long subjectAccountId,
        Long subjectEmployeeId,
        String details
    ) {
        SecurityAuditEvent e = new SecurityAuditEvent();
        if (actorId != null) e.actor = accounts.getReferenceById(actorId);
        if (subjectAccountId != null) e.subjectAccount = accounts.getReferenceById(
            subjectAccountId
        );
        if (subjectEmployeeId != null) e.subjectEmployee = employees.getReferenceById(
            subjectEmployeeId
        );
        e.eventType = type;
        e.details = details == null || details.length() <= 500
            ? details
            : details.substring(0, 500);
        events.save(e);
    }
}
