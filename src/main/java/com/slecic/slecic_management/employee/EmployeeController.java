package com.slecic.slecic_management.employee;

import com.slecic.slecic_management.common.exception.MissingResource;
import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.security.account.UserAccountService;
import com.slecic.slecic_management.security.authorization.EmployeeAccessService;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.data.domain.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/v1/employees")
public class EmployeeController {

    private final EmployeeRepository repo;
    private final MembershipService memberships;
    private final EmployeeAccessService access;
    private final UserAccountService accounts;
    private final CurrentUserService current;
    private final SecurityAuditService audit;

    public EmployeeController(
        EmployeeRepository r,
        MembershipService m,
        EmployeeAccessService a,
        UserAccountService u,
        CurrentUserService current,
        SecurityAuditService audit
    ) {
        repo = r;
        memberships = m;
        access = a;
        accounts = u;
        this.current = current;
        this.audit = audit;
    }

    public record Body(
        @NotBlank @Size(max = 50) String employeeNumber,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 30) String phone,
        @Size(max = 150) String jobTitle,
        @NotNull EmploymentStatus employmentStatus,
        @NotNull LocalDate dateJoined,
        LocalDate dateLeft,
        @NotNull Long departmentId
    ) {}

    public record UpdateBody(
        @NotBlank @Size(max = 50) String employeeNumber,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 30) String phone,
        @Size(max = 150) String jobTitle,
        @NotNull EmploymentStatus employmentStatus,
        @NotNull LocalDate dateJoined,
        LocalDate dateLeft
    ) {}

    public record View(
        Long id,
        String employeeNumber,
        String firstName,
        String lastName,
        String email,
        String phone,
        String jobTitle,
        EmploymentStatus employmentStatus,
        LocalDate dateJoined,
        LocalDate dateLeft
    ) {
        static View of(Employee e) {
            return new View(
                e.id,
                e.employeeNumber,
                e.firstName,
                e.lastName,
                e.email,
                e.phone,
                e.jobTitle,
                e.employmentStatus,
                e.dateJoined,
                e.dateLeft
            );
        }
    }

    @GetMapping
    @PreAuthorize("hasAuthority('EMPLOYEE_VIEW')")
    public Page<View> list(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) EmploymentStatus status,
        @RequestParam(required = false) Long departmentId,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        boolean global = access.organizationWide() || access.canManageEmployees();
        Set<Long> scopes = access.permittedDepartments();
        Long own = access.ownEmployeeId();
        boolean departmentScoped = access.canListDepartmentCoworkers();
        return repo
            .findAll(
                (r, q, cb) -> {
                    var p = cb.conjunction();
                    if (status != null) p = cb.and(p, cb.equal(r.get("employmentStatus"), status));
                    if (search != null && !search.isBlank()) {
                        String x = "%" + search.toLowerCase() + "%";
                        p = cb.and(
                            p,
                            cb.or(
                                cb.like(cb.lower(r.get("employeeNumber")), x),
                                cb.like(cb.lower(r.get("firstName")), x),
                                cb.like(cb.lower(r.get("lastName")), x)
                            )
                        );
                    }
                    if (departmentId != null) {
                        var sub = q.subquery(Long.class);
                        var m = sub.from(EmployeeDepartmentMembership.class);
                        sub.select(m.get("employee").get("id")).where(
                            cb.equal(m.get("department").get("id"), departmentId),
                            cb.isNull(m.get("endDate"))
                        );
                        p = cb.and(p, r.get("id").in(sub));
                    }
                    if (!global) {
                        if (!departmentScoped || scopes.isEmpty()) p = cb.and(p, cb.equal(r.get("id"), own));
                        else {
                            var sub = q.subquery(Long.class);
                            var m = sub.from(EmployeeDepartmentMembership.class);
                            sub.select(m.get("employee").get("id")).where(
                                m.get("department").get("id").in(scopes),
                                cb.isNull(m.get("endDate"))
                            );
                            p = cb.and(p, r.get("id").in(sub));
                        }
                    }
                    return p;
                },
                PageRequest.of(page, size, Sort.by("lastName", "firstName", "id"))
            )
            .map(View::of);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('EMPLOYEE_VIEW')")
    public View get(@PathVariable Long id) {
        access.assertCanView(id);
        return View.of(
            repo.findById(id).orElseThrow(() -> new MissingResource("Employee not found"))
        );
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAuthority('EMPLOYEE_CREATE') and hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<View> create(@Valid @RequestBody Body b) {
        access.assertCanManageDepartment(b.departmentId());
        Employee e = fill(new Employee(), b);
        repo.flush();
        memberships.createInitial(e.id, b.departmentId(), b.dateJoined());
        var actor = current.require();
        audit.record("EMPLOYEE_CREATED", actor.accountId(), null, e.id,
            "employeeNumber=" + e.employeeNumber + ";departmentId=" + b.departmentId());
        return ResponseEntity.status(201).body(View.of(e));
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAuthority('EMPLOYEE_UPDATE') and hasRole('SYSTEM_ADMIN')")
    public View update(@PathVariable Long id, @Valid @RequestBody UpdateBody b) {
        access.assertCanView(id);
        Employee e = repo.findById(id).orElseThrow(() -> new MissingResource("Employee not found"));
        if (
            !access.canManageEmployees() &&
            (b.employmentStatus() != e.employmentStatus ||
                !b.dateJoined().equals(e.dateJoined) ||
                !java.util.Objects.equals(b.dateLeft(), e.dateLeft))
        ) throw new org.springframework.security.access.AccessDeniedException(
            "Only system administrators can change employment status or dates"
        );
        EmploymentStatus previousStatus = e.employmentStatus;
        String before = "employeeNumber=" + e.employeeNumber + ";email=" + e.email
            + ";jobTitle=" + e.jobTitle + ";status=" + e.employmentStatus;
        accounts.synchronizeEmployeeEmail(id, b.email());
        Employee updated = fill(e, b);
        var actor = current.require();
        audit.record("EMPLOYEE_UPDATED", actor.accountId(), null, id,
            before + " -> employeeNumber=" + updated.employeeNumber + ";email=" + updated.email
                + ";jobTitle=" + updated.jobTitle + ";status=" + updated.employmentStatus);
        if (previousStatus != b.employmentStatus()) {
            audit.record("EMPLOYMENT_STATUS_CHANGED", actor.accountId(), null, id,
                "from=" + previousStatus + ";to=" + b.employmentStatus());
        }
        return View.of(updated);
    }

    private Employee fill(Employee e, Body b) {
        return fill(
            e,
            b.employeeNumber(),
            b.firstName(),
            b.lastName(),
            b.email(),
            b.phone(),
            b.jobTitle(),
            b.employmentStatus(),
            b.dateJoined(),
            b.dateLeft()
        );
    }

    private Employee fill(Employee e, UpdateBody b) {
        return fill(
            e,
            b.employeeNumber(),
            b.firstName(),
            b.lastName(),
            b.email(),
            b.phone(),
            b.jobTitle(),
            b.employmentStatus(),
            b.dateJoined(),
            b.dateLeft()
        );
    }

    private Employee fill(
        Employee e,
        String employeeNumber,
        String firstName,
        String lastName,
        String email,
        String phone,
        String jobTitle,
        EmploymentStatus status,
        LocalDate joined,
        LocalDate left
    ) {
        if (
            left != null && left.isBefore(joined)
        ) throw new com.slecic.slecic_management.common.exception.InvalidOperation(
            "dateLeft cannot precede dateJoined"
        );
        long excludedId = e.id == null ? 0L : e.id;
        if (
            repo.existsByEmployeeNumberAndIdNot(employeeNumber, excludedId)
        ) throw new com.slecic.slecic_management.common.exception.Conflict(
            "Employee number already exists"
        );
        if (
            repo.existsByEmailAndIdNot(email, excludedId)
        ) throw new com.slecic.slecic_management.common.exception.Conflict("Email already exists");
        e.employeeNumber = employeeNumber;
        e.firstName = firstName;
        e.lastName = lastName;
        e.email = email;
        e.phone = phone;
        e.jobTitle = jobTitle;
        e.employmentStatus = status;
        e.dateJoined = joined;
        e.dateLeft = left;
        return repo.save(e);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('EMPLOYEE_DEACTIVATE') and hasRole('SYSTEM_ADMIN')")
    @Transactional
    public View status(@PathVariable Long id, @Valid @RequestBody Status b) {
        access.assertCanView(id);
        Employee e = repo.findById(id).orElseThrow(() -> new MissingResource("Employee not found"));
        EmploymentStatus previous = e.employmentStatus;
        e.employmentStatus = b.status();
        repo.save(e);
        var actor = current.require();
        audit.record("EMPLOYMENT_STATUS_CHANGED", actor.accountId(), null, id,
            "from=" + previous + ";to=" + b.status());
        return View.of(e);
    }

    public record Status(@NotNull EmploymentStatus status) {}

    @PostMapping("/{id}/department-transfer")
    @PreAuthorize("hasAuthority('EMPLOYEE_UPDATE') and hasRole('SYSTEM_ADMIN')")
    public Object transfer(
        @PathVariable Long id,
        @Valid @RequestBody MembershipService.Transfer b
    ) {
        access.assertCanView(id);
        access.assertCanManageDepartment(b.newDepartmentId());
        return memberships.transfer(id, b);
    }

    @GetMapping("/{id}/department-history")
    @PreAuthorize("hasAuthority('EMPLOYEE_VIEW')")
    public Object history(@PathVariable Long id) {
        access.assertCanView(id);
        return memberships.history(id);
    }
}
