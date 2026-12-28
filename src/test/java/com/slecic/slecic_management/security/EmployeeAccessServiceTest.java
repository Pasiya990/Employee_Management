package com.slecic.slecic_management.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.slecic.slecic_management.common.exception.*;
import com.slecic.slecic_management.department.*;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.*;
import com.slecic.slecic_management.security.auth.*;
import com.slecic.slecic_management.security.authorization.*;
import com.slecic.slecic_management.security.permission.*;
import com.slecic.slecic_management.security.role.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EmployeeAccessServiceTest {

    @Mock
    CurrentUserService current;

    @Mock
    MembershipRepository memberships;

    @Test
    void employeeCanReadSelfButNotAnotherEmployee() {
        CurrentPrincipal p = principal("EMPLOYEE", 1L, null);
        when(current.require()).thenReturn(p);
        EmployeeAccessService access = new EmployeeAccessService(current, memberships);
        assertDoesNotThrow(() -> access.assertCanView(1L));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
            access.assertCanView(2L)
        );
        verify(memberships).findByEmployeeIdAndEndDateIsNull(2L);
    }

    @Test
    void departmentHeadCanReadOnlyEmployeesInCurrentDepartment() {
        CurrentPrincipal p = principal("DEPARTMENT_HEAD", 1L, 9L);
        when(current.require()).thenReturn(p);
        Employee target = new Employee();
        target.id = 2L;
        Department d = new Department();
        d.id = 9L;
        EmployeeDepartmentMembership membership = new EmployeeDepartmentMembership();
        membership.department = d;
        when(memberships.findByEmployeeIdAndEndDateIsNull(2L)).thenReturn(List.of(membership));
        EmployeeAccessService access = new EmployeeAccessService(current, memberships);
        assertDoesNotThrow(() -> access.assertCanView(2L));
        when(memberships.findByEmployeeIdAndEndDateIsNull(3L)).thenReturn(List.of());
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
            access.assertCanView(3L)
        );
    }

    @Test
    void employeeWithDepartmentScopedRoleCannotReadCoworker() {
        CurrentPrincipal p = principal("EMPLOYEE", 1L, 9L);
        when(current.require()).thenReturn(p);
        Department department = new Department();
        department.id = 9L;
        EmployeeDepartmentMembership membership = new EmployeeDepartmentMembership();
        membership.department = department;
        when(memberships.findByEmployeeIdAndEndDateIsNull(2L)).thenReturn(List.of(membership));

        EmployeeAccessService access = new EmployeeAccessService(current, memberships);
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
            access.assertCanView(2L)
        );
        assertFalse(access.canListDepartmentCoworkers());
    }

    @Test
    void chairmanCanReadAcrossDepartmentsButCannotManageDepartments() {
        CurrentPrincipal p = principal("CHAIRMAN", 1L, null);
        when(current.require()).thenReturn(p);
        EmployeeAccessService access = new EmployeeAccessService(current, memberships);

        assertDoesNotThrow(() -> access.assertCanView(2L));
        assertTrue(access.canListDepartmentCoworkers());
        assertFalse(access.canManageEmployees());
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
            access.assertCanManageDepartment(9L)
        );
        verifyNoInteractions(memberships);
    }

    @Test
    void generalManagerCanReadAcrossDepartmentsButCannotManageDepartments() {
        CurrentPrincipal p = principal("GENERAL_MANAGER", 1L, null);
        when(current.require()).thenReturn(p);
        EmployeeAccessService access = new EmployeeAccessService(current, memberships);

        assertDoesNotThrow(() -> access.assertCanView(2L));
        assertTrue(access.canListDepartmentCoworkers());
        assertFalse(access.canManageEmployees());
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
            access.assertCanManageDepartment(9L)
        );
        verifyNoInteractions(memberships);
    }

    @Test
    void systemAdminCanViewAndManageAcrossDepartments() {
        CurrentPrincipal p = principal("SYSTEM_ADMIN", 1L, null);
        when(current.require()).thenReturn(p);
        EmployeeAccessService access = new EmployeeAccessService(current, memberships);

        assertDoesNotThrow(() -> access.assertCanView(2L));
        assertTrue(access.canListDepartmentCoworkers());
        assertTrue(access.canManageEmployees());
        assertDoesNotThrow(() -> access.assertCanManageDepartment(9L));
        verifyNoInteractions(memberships);
    }

    @Test
    void nullEmployeeIdsAreDeniedWithoutRepositoryAccess() {
        CurrentPrincipal principal = principal("EMPLOYEE", null, null);
        when(current.require()).thenReturn(principal);
        EmployeeAccessService access = new EmployeeAccessService(current, memberships);

        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
            access.assertCanView(null)
        );
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
            access.assertCanView(2L)
        );
        verifyNoInteractions(memberships);
    }

    private static CurrentPrincipal principal(String code, Long employeeId, Long departmentId) {
        Employee e = new Employee();
        e.id = employeeId;
        e.employmentStatus = EmploymentStatus.ACTIVE;
        UserAccount a = new UserAccount();
        a.id = employeeId == null ? 100L : employeeId + 100;
        a.employee = e;
        a.email = "user@example.org";
        a.passwordHash = "hash";
        a.accountStatus = AccountStatus.ACTIVE;
        SystemRole r = new SystemRole();
        r.code = code;
        Permission permission = new Permission();
        permission.code = "EMPLOYEE_VIEW";
        RolePermission rp = new RolePermission();
        rp.role = r;
        rp.permission = permission;
        r.rolePermissions = List.of(rp);
        EmployeeRoleAssignment assignment = new EmployeeRoleAssignment();
        assignment.role = r;
        if (departmentId != null) {
            Department d = new Department();
            d.id = departmentId;
            assignment.department = d;
        }
        return new CurrentPrincipal(
            a,
            List.of(assignment),
            departmentId == null ? Set.of() : Set.of(departmentId)
        );
    }
}
