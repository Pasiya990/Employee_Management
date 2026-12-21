package com.slecic.slecic_management.security.account;

import com.slecic.slecic_management.common.exception.*;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.security.assignment.EmployeeRoleAssignmentRepository;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.auth.*;
import java.time.*;
import org.springframework.data.domain.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAccountService {

    private final UserAccountRepository accounts;
    private final EmployeeRepository employees;
    private final PasswordEncoder encoder;
    private final SessionRevocationService sessions;
    private final SecurityAuditService audit;
    private final CurrentUserService current;
    private final EmployeeRoleAssignmentRepository assignments;

    public UserAccountService(
        UserAccountRepository a,
        EmployeeRepository e,
        PasswordEncoder p,
        SessionRevocationService s,
        SecurityAuditService audit,
        CurrentUserService current,
        EmployeeRoleAssignmentRepository assignments
    ) {
        accounts = a;
        employees = e;
        encoder = p;
        sessions = s;
        this.audit = audit;
        this.current = current;
        this.assignments = assignments;
    }

    public record View(
        Long id,
        Long employeeId,
        String email,
        AccountStatus status,
        LocalDateTime lastLoginAt,
        LocalDateTime passwordChangedAt,
        LocalDateTime createdAt
    ) {}

    @Transactional(readOnly = true)
    public Page<View> list(Pageable p) {
        return accounts.findAllBy(p).map(UserAccountService::view);
    }

    @Transactional(readOnly = true)
    public View get(Long id) {
        return view(
            accounts.findById(id).orElseThrow(() -> new MissingResource("Account not found"))
        );
    }

    @Transactional
    public View create(Long employeeId, String email, String password) {
        PasswordPolicy.validate(password);
        Employee e = employees
            .findById(employeeId)
            .orElseThrow(() -> new MissingResource("Employee not found"));
        if (e.employmentStatus != EmploymentStatus.ACTIVE) throw new InvalidOperation(
            "Only active employees can receive accounts"
        );
        if (!e.email.equalsIgnoreCase(email.trim())) throw new InvalidOperation(
            "Login email must match the employee contact email"
        );
        if (accounts.existsByEmployeeId(employeeId)) throw new Conflict(
            "Employee already has an account"
        );
        if (accounts.existsByEmailIgnoreCase(email.trim())) throw new Conflict(
            "Login email already exists"
        );
        UserAccount a = new UserAccount();
        a.employee = e;
        a.email = email.trim();
        a.passwordHash = encoder.encode(password);
        a.accountStatus = AccountStatus.ACTIVE;
        a.passwordChangedAt = LocalDateTime.now();
        UserAccount saved = accounts.save(a);
        var actor = current.require();
        audit.record("USER_ACCOUNT_CREATED", actor.accountId(), saved.id, e.id, null);
        return view(saved);
    }

    @Transactional
    public void recordLogin(String email) {
        UserAccount a = accounts
            .findByEmailIgnoreCase(email)
            .orElseThrow(() -> new MissingResource("Account not found"));
        a.lastLoginAt = LocalDateTime.now();
        accounts.save(a);
    }

    @Transactional
    public void synchronizeEmployeeEmail(Long employeeId, String email) {
        var account = accounts.findByEmployeeId(employeeId).orElse(null);
        if (account == null) return;
        String normalized = email.trim();
        if (
            accounts
                .findByEmailIgnoreCase(normalized)
                .filter(other -> !other.id.equals(account.id))
                .isPresent()
        ) throw new Conflict("Login email already exists");
        if (!account.email.equalsIgnoreCase(normalized)) {
            account.email = normalized;
            accounts.save(account);
            var actor = current.require();
            audit.record("ACCOUNT_EMAIL_CHANGED", actor.accountId(), account.id, employeeId, null);
        }
    }

    @Transactional
    public View status(Long id, AccountStatus status) {
        UserAccount a = accounts
            .findById(id)
            .orElseThrow(() -> new MissingResource("Account not found"));
        var actor = current.require();
        if (
            status != AccountStatus.ACTIVE && actor.accountId().equals(a.id)
        ) throw new InvalidOperation("You cannot disable your own account");
        if (
            status != AccountStatus.ACTIVE &&
            assignments
                .findEffectiveForEmployee(a.employee.id, LocalDate.now())
                .stream()
                .anyMatch(x -> x.role.code.equals("SYSTEM_ADMIN")) &&
            assignments.countEffectiveRole("SYSTEM_ADMIN", LocalDate.now()) <= 1
        ) throw new InvalidOperation("The last active system administrator cannot be disabled");
        a.accountStatus = status;
        if (status != AccountStatus.ACTIVE) sessions.revoke(
            new CurrentPrincipal(a, java.util.List.of(), java.util.Set.of())
        );
        UserAccount saved = accounts.save(a);
        audit.record(
            "USER_ACCOUNT_STATUS_CHANGED",
            actor.accountId(),
            saved.id,
            saved.employee.id,
            status.name()
        );
        return view(saved);
    }

    @Transactional
    public void changePassword(CurrentPrincipal p, String current, String next) {
        PasswordPolicy.validate(next);
        UserAccount a = accounts
            .findById(p.accountId())
            .orElseThrow(() -> new MissingResource("Account not found"));
        if (!encoder.matches(current, a.passwordHash)) throw new InvalidOperation(
            "Current password is incorrect"
        );
        if (encoder.matches(next, a.passwordHash)) throw new InvalidOperation(
            "New password must differ from the current password"
        );
        a.passwordHash = encoder.encode(next);
        a.passwordChangedAt = LocalDateTime.now();
        accounts.save(a);
        sessions.revoke(p);
    }

    private static View view(UserAccount a) {
        return new View(
            a.id,
            a.employee.id,
            a.email,
            a.accountStatus,
            a.lastLoginAt,
            a.passwordChangedAt,
            a.createdAt
        );
    }
}
