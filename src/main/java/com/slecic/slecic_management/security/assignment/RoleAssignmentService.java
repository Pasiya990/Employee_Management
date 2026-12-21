package com.slecic.slecic_management.security.assignment;

import com.slecic.slecic_management.common.exception.*;
import com.slecic.slecic_management.department.*;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.auth.*;
import com.slecic.slecic_management.security.role.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoleAssignmentService {

    private final EmployeeRoleAssignmentRepository assignments;
    private final EmployeeRepository employees;
    private final SystemRoleRepository roles;
    private final DepartmentRepository departments;
    private final MembershipRepository memberships;
    private final CurrentUserService current;
    private final SecurityAuditService audit;

    public RoleAssignmentService(
        EmployeeRoleAssignmentRepository a,
        EmployeeRepository e,
        SystemRoleRepository r,
        DepartmentRepository d,
        MembershipRepository m,
        CurrentUserService c,
        SecurityAuditService audit
    ) {
        assignments = a;
        employees = e;
        roles = r;
        departments = d;
        memberships = m;
        current = c;
        this.audit = audit;
    }

    public record Request(
        @jakarta.validation.constraints.NotNull Long roleId,
        Long departmentId,
        @jakarta.validation.constraints.NotNull LocalDate startDate
    ) {}

    public record View(
        Long id,
        String roleCode,
        String roleName,
        Long departmentId,
        String departmentName,
        LocalDate startDate,
        LocalDate endDate,
        boolean active
    ) {}

    @Transactional(readOnly = true)
    public List<View> history(Long employeeId) {
        if (!employees.existsById(employeeId)) throw new MissingResource("Employee not found");
        return assignments
            .findHistoryForEmployee(employeeId)
            .stream()
            .map(a ->
                view(
                    a,
                    a.revokedAt == null &&
                        (a.endDate == null || !a.endDate.isBefore(LocalDate.now())) &&
                        !a.startDate.isAfter(LocalDate.now())
                )
            )
            .toList();
    }

    @Transactional
    public View assign(Long employeeId, Request request) {
        CurrentPrincipal actor = current.require();
        if (actor.employeeId().equals(employeeId)) throw new InvalidOperation(
            "Users cannot assign roles to themselves"
        );
        Employee employee = employees
            .findById(employeeId)
            .orElseThrow(() -> new MissingResource("Employee not found"));
        if (employee.employmentStatus != EmploymentStatus.ACTIVE) throw new InvalidOperation(
            "Only active employees can receive role assignments"
        );
        SystemRole role = roles
            .findById(request.roleId())
            .orElseThrow(() -> new MissingResource("Role not found"));
        if (!role.active) throw new InvalidOperation("Inactive role cannot be assigned");
        Department dept = null;
        if (request.departmentId() != null) {
            dept = departments
                .findById(request.departmentId())
                .orElseThrow(() -> new MissingResource("Department not found"));
            if (!dept.active) throw new InvalidOperation("Inactive department cannot be assigned");
            Long departmentScope = dept.id;
            boolean member = memberships
                .findByEmployeeIdAndEndDateIsNull(employeeId)
                .stream()
                .anyMatch(m -> m.department.id.equals(departmentScope));
            if (!member) throw new InvalidOperation(
                "Department-scoped role must match the employee's current department"
            );
        }
        if (role.code.equals("DEPARTMENT_HEAD") && dept == null) throw new InvalidOperation(
            "Department Head role requires a department scope"
        );
        if (
            (role.code.equals("CHAIRMAN") || role.code.equals("GENERAL_MANAGER")) && dept != null
        ) throw new InvalidOperation("Organization-wide role cannot have a department scope");
        if (
            assignments.existsByEmployeeIdAndRoleIdAndDepartmentIdAndEndDateIsNullAndRevokedAtIsNull(
                employeeId,
                role.id,
                dept == null ? null : dept.id
            )
        ) throw new Conflict("Equivalent active role assignment already exists");
        EmployeeRoleAssignment a = new EmployeeRoleAssignment();
        a.employee = employee;
        a.role = role;
        a.department = dept;
        a.assignedBy = employees.findById(actor.employeeId()).orElseThrow();
        a.startDate = request.startDate();
        EmployeeRoleAssignment saved = assignments.save(a);
        audit.record(
            "ROLE_ASSIGNED",
            actor.accountId(),
            null,
            employeeId,
            role.code + ";department=" + (dept == null ? "organization" : dept.id)
        );
        return view(saved, !request.startDate().isAfter(LocalDate.now()));
    }

    @Transactional
    public View revoke(Long employeeId, Long assignmentId) {
        EmployeeRoleAssignment a = assignments
            .findById(assignmentId)
            .orElseThrow(() -> new MissingResource("Role assignment not found"));
        if (!a.employee.id.equals(employeeId)) throw new MissingResource(
            "Role assignment not found"
        );
        if (a.revokedAt != null) return view(a, false);
        var actor = current.require();
        if (
            a.role.code.equals("SYSTEM_ADMIN") && actor.employeeId().equals(employeeId)
        ) throw new InvalidOperation(
            "Administrators cannot revoke their own system administrator role"
        );
        if (
            a.role.code.equals("SYSTEM_ADMIN") &&
            assignments.countEffectiveRole("SYSTEM_ADMIN", LocalDate.now()) <= 1
        ) throw new InvalidOperation("The last active system administrator role cannot be revoked");
        a.revokedAt = LocalDateTime.now();
        EmployeeRoleAssignment saved = assignments.save(a);
        audit.record(
            "ROLE_REVOKED",
            actor.accountId(),
            null,
            a.employee.id,
            a.role.code + ";assignment=" + a.id
        );
        return view(saved, false);
    }

    private static View view(EmployeeRoleAssignment a, boolean active) {
        return new View(
            a.id,
            a.role.code,
            a.role.name,
            a.department == null ? null : a.department.id,
            a.department == null ? null : a.department.name,
            a.startDate,
            a.endDate,
            active
        );
    }
}
