package com.slecic.slecic_management.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.employee.Employee;
import com.slecic.slecic_management.employee.EmploymentStatus;
import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.EmployeeRoleAssignment;
import com.slecic.slecic_management.security.auth.*;
import com.slecic.slecic_management.security.authorization.TaskAccessService;
import com.slecic.slecic_management.security.role.SystemRole;
import com.slecic.slecic_management.task.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TaskAccessServiceTest {

    @Mock CurrentUserService current;
    @Mock MembershipRepository memberships;

    @Test
    void departmentHeadCanViewOnlyTasksInAuthorizedDepartments() {
        when(current.require()).thenReturn(principal("DEPARTMENT_HEAD", 1L, Set.of(10L)));
        TaskAccessService access = new TaskAccessService(current, memberships);

        assertDoesNotThrow(() -> access.assertCanView(task(10L)));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
            () -> access.assertCanView(task(11L)));
    }

    @Test
    void employeeCanViewAssignedTaskAndTasksInCurrentCollaborationDepartment() {
        when(current.require()).thenReturn(principal("EMPLOYEE", 1L, Set.of()));
        when(memberships.findByEmployeeIdAndEndDateIsNull(1L)).thenReturn(List.of(membership(20L)));
        TaskAccessService access = new TaskAccessService(current, memberships);

        Task assigned = task(11L);
        TaskAssignee assignment = new TaskAssignee();
        assignment.employee = employee(1L);
        assigned.assigneeLinks.add(assignment);
        assertDoesNotThrow(() -> access.assertCanView(assigned));
        assertDoesNotThrow(() -> access.assertCanView(task(20L)));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
            () -> access.assertCanView(task(30L)));
    }

    @Test
    void onlyOwningDepartmentHeadCanApprove() {
        TaskAccessService access = new TaskAccessService(current, memberships);
        Task task = task(10L);
        when(current.require()).thenReturn(principal("GENERAL_MANAGER", 1L, Set.of()));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
            () -> access.assertCanApprove(task));
        when(current.require()).thenReturn(principal("DEPARTMENT_HEAD", 1L, Set.of(10L)));
        assertDoesNotThrow(() -> access.assertCanApprove(task));
    }

    private static Task task(Long departmentId) {
        Task task = new Task();
        task.ownerDepartment = department(departmentId);
        task.collaboratingDepartments = new LinkedHashSet<>();
        task.assigneeLinks = new LinkedHashSet<>();
        return task;
    }

    private static EmployeeDepartmentMembership membership(Long departmentId) {
        EmployeeDepartmentMembership membership = new EmployeeDepartmentMembership();
        membership.department = department(departmentId);
        return membership;
    }

    private static Department department(Long id) {
        Department department = new Department();
        department.id = id;
        return department;
    }

    private static Employee employee(Long id) {
        Employee employee = new Employee();
        employee.id = id;
        employee.employmentStatus = EmploymentStatus.ACTIVE;
        return employee;
    }

    private static CurrentPrincipal principal(String code, Long id, Set<Long> scope) {
        UserAccount account = new UserAccount();
        account.id = id + 50;
        account.employee = employee(id);
        account.email = "employee@example.org";
        account.passwordHash = "hash";
        account.accountStatus = AccountStatus.ACTIVE;
        SystemRole role = new SystemRole();
        role.code = code;
        role.rolePermissions = List.of();
        EmployeeRoleAssignment assignment = new EmployeeRoleAssignment();
        assignment.role = role;
        if (code.equals("DEPARTMENT_HEAD")) assignment.department = department(scope.iterator().next());
        return new CurrentPrincipal(account, List.of(assignment), scope);
    }
}
