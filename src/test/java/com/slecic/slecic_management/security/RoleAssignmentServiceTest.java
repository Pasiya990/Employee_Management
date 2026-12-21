package com.slecic.slecic_management.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.slecic.slecic_management.common.exception.InvalidOperation;
import com.slecic.slecic_management.department.*;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.*;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.auth.*;
import com.slecic.slecic_management.security.role.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RoleAssignmentServiceTest {

    @Mock
    EmployeeRoleAssignmentRepository assignments;

    @Mock
    EmployeeRepository employees;

    @Mock
    SystemRoleRepository roles;

    @Mock
    DepartmentRepository departments;

    @Mock
    MembershipRepository memberships;

    @Mock
    CurrentUserService current;

    @Mock
    SecurityAuditService audit;

    RoleAssignmentService service;
    CurrentPrincipal actor;

    @BeforeEach
    void setup() {
        service = new RoleAssignmentService(
            assignments,
            employees,
            roles,
            departments,
            memberships,
            current,
            audit
        );
        Employee e = new Employee();
        e.id = 10L;
        e.employmentStatus = EmploymentStatus.ACTIVE;
        UserAccount a = new UserAccount();
        a.id = 8L;
        a.employee = e;
        a.email = "admin@example.org";
        a.passwordHash = "hash";
        a.accountStatus = com.slecic.slecic_management.security.account.AccountStatus.ACTIVE;
        actor = new CurrentPrincipal(a, List.of(), Set.of());
        when(current.require()).thenReturn(actor);
    }

    @Test
    void preventsSelfRoleAssignmentBeforeAnyRepositoryMutation() {
        assertThrows(InvalidOperation.class, () ->
            service.assign(
                10L,
                new RoleAssignmentService.Request(1L, null, java.time.LocalDate.now())
            )
        );
        verify(assignments, never()).save(any());
    }

    @Test
    void departmentHeadMustHaveDepartmentScope() {
        Employee e = new Employee();
        e.id = 11L;
        e.employmentStatus = EmploymentStatus.ACTIVE;
        SystemRole r = new SystemRole();
        r.id = 1L;
        r.code = "DEPARTMENT_HEAD";
        r.active = true;
        when(employees.findById(11L)).thenReturn(Optional.of(e));
        when(roles.findById(1L)).thenReturn(Optional.of(r));
        assertThrows(InvalidOperation.class, () ->
            service.assign(
                11L,
                new RoleAssignmentService.Request(1L, null, java.time.LocalDate.now())
            )
        );
        verify(assignments, never()).save(any());
    }

    @Test
    void cannotRevokeTheLastSystemAdministrator() {
        Employee target = new Employee();
        target.id = 11L;
        SystemRole role = new SystemRole();
        role.code = "SYSTEM_ADMIN";
        EmployeeRoleAssignment assignment = new EmployeeRoleAssignment();
        assignment.id = 30L;
        assignment.employee = target;
        assignment.role = role;
        when(assignments.findById(30L)).thenReturn(Optional.of(assignment));
        when(assignments.countEffectiveRole(eq("SYSTEM_ADMIN"), any())).thenReturn(1L);
        assertThrows(InvalidOperation.class, () -> service.revoke(11L, 30L));
        verify(assignments, never()).save(any());
    }

    @Test
    void assignmentAndRevocationEachCreateAuditEvents() {
        Employee target = new Employee();
        target.id = 11L;
        target.employmentStatus = EmploymentStatus.ACTIVE;
        SystemRole role = new SystemRole();
        role.id = 4L;
        role.code = "EMPLOYEE";
        role.name = "Employee";
        role.active = true;
        when(employees.findById(11L)).thenReturn(Optional.of(target));
        when(employees.findById(10L)).thenReturn(Optional.of(actorUser()));
        when(roles.findById(4L)).thenReturn(Optional.of(role));
        when(assignments.save(any())).thenAnswer(invocation -> {
            EmployeeRoleAssignment saved = invocation.getArgument(0);
            saved.id = 31L;
            return saved;
        });

        service.assign(11L, new RoleAssignmentService.Request(4L, null, java.time.LocalDate.now()));

        EmployeeRoleAssignment assigned = new EmployeeRoleAssignment();
        assigned.id = 31L;
        assigned.employee = target;
        assigned.role = role;
        assigned.startDate = java.time.LocalDate.now();
        when(assignments.findById(31L)).thenReturn(Optional.of(assigned));
        service.revoke(11L, 31L);

        verify(audit).record("ROLE_ASSIGNED", 8L, null, 11L, "EMPLOYEE;department=organization");
        verify(audit).record(eq("ROLE_REVOKED"), eq(8L), isNull(), eq(11L), contains("assignment=31"));
    }

    private Employee actorUser() {
        return actorEmployee();
    }

    private Employee actorEmployee() {
        Employee employee = new Employee();
        employee.id = 10L;
        employee.employmentStatus = EmploymentStatus.ACTIVE;
        return employee;
    }
}
