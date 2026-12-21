package com.slecic.slecic_management.security.auth;

import com.slecic.slecic_management.common.exception.*;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.*;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.role.*;
import java.time.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BootstrapAdminService {

    private final EmployeeRepository employees;
    private final UserAccountRepository accounts;
    private final SystemRoleRepository roles;
    private final EmployeeRoleAssignmentRepository assignments;
    private final PasswordEncoder encoder;
    private final SecurityAuditService audit;

    public BootstrapAdminService(
        EmployeeRepository e,
        UserAccountRepository a,
        SystemRoleRepository r,
        EmployeeRoleAssignmentRepository x,
        PasswordEncoder p,
        SecurityAuditService audit
    ) {
        employees = e;
        accounts = a;
        roles = r;
        assignments = x;
        encoder = p;
        this.audit = audit;
    }

    @Transactional
    public void bootstrap(String email, String password) {
        if (assignments.existsActiveRole("SYSTEM_ADMIN", LocalDate.now())) return;
        if (email == null || email.isBlank()) return;
        PasswordPolicy.validate(password);
        Employee e = employees
            .findByEmailIgnoreCase(email.trim())
            .orElseThrow(() -> new InvalidOperation("Bootstrap employee was not found by email"));
        if (e.employmentStatus != EmploymentStatus.ACTIVE) throw new InvalidOperation(
            "Bootstrap employee must be active"
        );
        UserAccount account = accounts.findByEmployeeId(e.id).orElseGet(() -> {
            UserAccount a = new UserAccount();
            a.employee = e;
            a.email = e.email;
            a.passwordHash = encoder.encode(password);
            a.passwordChangedAt = LocalDateTime.now();
            a.accountStatus = AccountStatus.ACTIVE;
            return accounts.save(a);
        });
        if (!account.email.equalsIgnoreCase(email.trim())) throw new InvalidOperation(
            "Bootstrap email must match the existing account email"
        );
        if (account.accountStatus != AccountStatus.ACTIVE) throw new InvalidOperation(
            "Bootstrap account exists but is not active; it will not be silently re-enabled"
        );
        SystemRole role = roles
            .findByCode("SYSTEM_ADMIN")
            .orElseThrow(() -> new InvalidOperation("Seeded SYSTEM_ADMIN role is missing"));
        EmployeeRoleAssignment a = new EmployeeRoleAssignment();
        a.employee = e;
        a.assignedBy = e;
        a.role = role;
        a.startDate = LocalDate.now();
        assignments.save(a);
        audit.record("BOOTSTRAP_ADMIN_CREATED", account.id, account.id, e.id, null);
    }
}
