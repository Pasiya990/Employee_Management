package com.slecic.slecic_management.membership;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.slecic.slecic_management.common.exception.*;
import com.slecic.slecic_management.department.*;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MembershipService {

    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final MembershipRepository memberships;
    private final CurrentUserService current;
    private final SecurityAuditService audit;

    public MembershipService(
        EmployeeRepository e, DepartmentRepository d, MembershipRepository m,
        CurrentUserService current, SecurityAuditService audit
    ) {
        employees = e;
        departments = d;
        memberships = m;
        this.current = current;
        this.audit = audit;
    }

    public record Transfer(
        @JsonProperty("new_department_id") @NotNull Long newDepartmentId,
        @JsonProperty("transfer_date") @NotNull LocalDate transferDate,
        @Size(max = 500) String reason
    ) {}

    public record History(
        String departmentName,
        String departmentCode,
        LocalDate startDate,
        LocalDate endDate,
        boolean current
    ) {}

    @Transactional
    public void createInitial(Long employeeId, Long departmentId, LocalDate startDate) {
        Employee employee = employees
            .lockById(employeeId)
            .orElseThrow(() -> new MissingResource("Employee not found"));
        Department dept = departments
            .findById(departmentId)
            .orElseThrow(() -> new MissingResource("Department not found"));
        if (!dept.active) throw new InvalidOperation("Department is inactive");
        if (
            startDate.isBefore(employee.dateJoined) ||
            (employee.dateLeft != null && startDate.isAfter(employee.dateLeft))
        ) throw new InvalidOperation(
            "Membership date must fall within the employee's employment dates"
        );
        if (memberships.findCurrentForUpdate(employeeId).isPresent()) throw new Conflict(
            "Employee already has a current department"
        );
        if (
            memberships
                .findByEmployeeIdOrderByStartDateDesc(employeeId)
                .stream()
                .anyMatch(m -> m.endDate == null || !m.endDate.isBefore(startDate))
        ) throw new InvalidOperation("Initial membership overlaps existing history");
        EmployeeDepartmentMembership m = new EmployeeDepartmentMembership();
        m.employee = employee;
        m.department = dept;
        m.startDate = startDate;
        m.primary = true;
        memberships.save(m);
    }

    @Transactional
    public History transfer(Long employeeId, Transfer request) {
        Employee employee = employees
            .lockById(employeeId)
            .orElseThrow(() -> new MissingResource("Employee not found"));
        Department dept = departments
            .findById(request.newDepartmentId())
            .orElseThrow(() -> new MissingResource("Department not found"));
        if (!dept.active) throw new InvalidOperation("New department is inactive");
        if (
            request.transferDate().isBefore(employee.dateJoined) ||
            (employee.dateLeft != null && request.transferDate().isAfter(employee.dateLeft))
        ) throw new InvalidOperation(
            "Transfer date must fall within the employee's employment dates"
        );
        EmployeeDepartmentMembership current = memberships
            .findCurrentForUpdate(employeeId)
            .orElseThrow(() ->
                new InvalidOperation("Employee has no current department membership")
            );
        if (!request.transferDate().isAfter(current.startDate)) throw new InvalidOperation(
            "Transfer date must be after current membership start date"
        );
        if (current.department.id.equals(dept.id)) throw new InvalidOperation(
            "Employee already belongs to this department"
        );
        if (
            memberships
                .findByEmployeeIdOrderByStartDateDesc(employeeId)
                .stream()
                .filter(m -> !m.id.equals(current.id))
                .anyMatch(m -> m.endDate == null || !m.endDate.isBefore(request.transferDate()))
        ) throw new InvalidOperation("Transfer date overlaps existing membership history");
        current.endDate = request.transferDate().minusDays(1);
        memberships.save(current);
        EmployeeDepartmentMembership next = new EmployeeDepartmentMembership();
        next.employee = employee;
        next.department = dept;
        next.startDate = request.transferDate();
        next.primary = true;
        next.transferReason = request.reason();
        memberships.saveAndFlush(next);
        var actor = this.current.require();
        audit.record("EMPLOYEE_DEPARTMENT_TRANSFERRED", actor.accountId(), null, employeeId,
            "fromDepartmentId=" + current.department.id + ";toDepartmentId=" + dept.id
                + ";transferDate=" + request.transferDate() + ";reason=" + request.reason());
        return new History(dept.name, dept.code, next.startDate, null, true);
    }

    @Transactional(readOnly = true)
    public List<History> history(Long id) {
        if (!employees.existsById(id)) throw new MissingResource("Employee not found");
        return memberships
            .findByEmployeeIdOrderByStartDateDesc(id)
            .stream()
            .map(m ->
                new History(
                    m.department.name,
                    m.department.code,
                    m.startDate,
                    m.endDate,
                    m.endDate == null
                )
            )
            .toList();
    }
}
