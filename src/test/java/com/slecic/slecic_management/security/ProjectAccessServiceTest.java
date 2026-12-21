package com.slecic.slecic_management.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.project.Project;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.EmployeeRoleAssignment;
import com.slecic.slecic_management.security.auth.*;
import com.slecic.slecic_management.security.authorization.ProjectAccessService;
import com.slecic.slecic_management.security.permission.Permission;
import com.slecic.slecic_management.security.role.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectAccessServiceTest {

    @Mock CurrentUserService current;
    @Mock MembershipRepository memberships;

    @Test
    void departmentHeadCanAccessProjectsInScopeOnly() {
        when(current.require()).thenReturn(principal("DEPARTMENT_HEAD", 10L, Set.of(1L)));
        ProjectAccessService access = new ProjectAccessService(current, memberships);

        assertDoesNotThrow(() -> access.assertCanView(project(1L)));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
            () -> access.assertCanView(project(2L)));
    }

    @Test
    void employeeCanAccessProjectParticipatedByCurrentDepartment() {
        when(current.require()).thenReturn(principal("EMPLOYEE", 10L, Set.of()));
        when(memberships.findByEmployeeIdAndEndDateIsNull(10L)).thenReturn(List.of(membership(3L)));
        ProjectAccessService access = new ProjectAccessService(current, memberships);

        assertDoesNotThrow(() -> access.assertCanView(project(3L)));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
            () -> access.assertCanView(project(4L)));
    }

    @Test
    void chairmanAndGeneralManagerHaveOrganizationWideAccess() {
        for (String role : List.of("CHAIRMAN", "GENERAL_MANAGER")) {
            when(current.require()).thenReturn(principal(role, 10L, Set.of()));
            ProjectAccessService access = new ProjectAccessService(current, memberships);
            assertDoesNotThrow(() -> access.assertCanView(project(99L)));
        }
        verifyNoInteractions(memberships);
    }

    @Test
    void systemAdministratorHasNoImplicitProjectVisibility() {
        when(current.require()).thenReturn(principal("SYSTEM_ADMIN", 10L, Set.of()));
        ProjectAccessService access = new ProjectAccessService(current, memberships);

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
            () -> access.assertCanView(project(1L)));
    }

    private static Project project(Long departmentId) {
        Project project = new Project();
        Department department = new Department();
        department.id = departmentId;
        project.participatingDepartments = Set.of(department);
        return project;
    }

    private static EmployeeDepartmentMembership membership(Long departmentId) {
        Department department = new Department();
        department.id = departmentId;
        EmployeeDepartmentMembership membership = new EmployeeDepartmentMembership();
        membership.department = department;
        return membership;
    }

    private static CurrentPrincipal principal(String roleCode, Long employeeId, Set<Long> scopes) {
        Employee employee = new Employee();
        employee.id = employeeId;
        employee.employmentStatus = EmploymentStatus.ACTIVE;
        UserAccount account = new UserAccount();
        account.id = employeeId + 100;
        account.employee = employee;
        account.email = "user@example.org";
        account.passwordHash = "hash";
        account.accountStatus = AccountStatus.ACTIVE;
        SystemRole role = new SystemRole();
        role.code = roleCode;
        Permission permission = new Permission();
        permission.code = "PROJECT_VIEW";
        RolePermission rolePermission = new RolePermission();
        rolePermission.role = role;
        rolePermission.permission = permission;
        role.rolePermissions = List.of(rolePermission);
        EmployeeRoleAssignment assignment = new EmployeeRoleAssignment();
        assignment.role = role;
        if (roleCode.equals("DEPARTMENT_HEAD")) {
            Department department = new Department();
            department.id = scopes.iterator().next();
            assignment.department = department;
        }
        return new CurrentPrincipal(account, List.of(assignment), scopes);
    }
}
