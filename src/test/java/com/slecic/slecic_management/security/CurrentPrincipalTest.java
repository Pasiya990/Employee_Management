package com.slecic.slecic_management.security;

import static org.junit.jupiter.api.Assertions.*;

import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.EmployeeRoleAssignment;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.permission.Permission;
import com.slecic.slecic_management.security.role.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CurrentPrincipalTest {

    @Test
    void departmentHeadGetsOnlyCurrentDepartmentScope() {
        var p = principal("DEPARTMENT_HEAD", 14L, Set.of(14L));
        assertEquals(Set.of(14L), p.departmentIds());
        assertTrue(
            p
                .getAuthorities()
                .stream()
                .anyMatch(a -> a.getAuthority().equals("EMPLOYEE_VIEW"))
        );
    }

    @Test
    void ordinaryEmployeeRoleDoesNotGrantCoworkerDepartmentScope() {
        var p = principal("EMPLOYEE", 14L, Set.of(14L));
        assertTrue(p.departmentIds().isEmpty());
    }

    private CurrentPrincipal principal(
        String roleCode,
        Long departmentId,
        Set<Long> currentDepartments
    ) {
        Employee e = new Employee();
        e.id = 4L;
        e.employmentStatus = EmploymentStatus.ACTIVE;
        UserAccount a = new UserAccount();
        a.id = 5L;
        a.employee = e;
        a.email = "a@example.org";
        a.passwordHash = "hash";
        a.accountStatus = AccountStatus.ACTIVE;
        SystemRole role = new SystemRole();
        role.id = 1L;
        role.code = roleCode;
        Permission permission = new Permission();
        permission.code = "EMPLOYEE_VIEW";
        RolePermission rp = new RolePermission();
        rp.role = role;
        rp.permission = permission;
        role.rolePermissions = List.of(rp);
        Department d = new Department();
        d.id = departmentId;
        EmployeeRoleAssignment assignment = new EmployeeRoleAssignment();
        assignment.role = role;
        assignment.department = d;
        return new CurrentPrincipal(a, List.of(assignment), currentDepartments);
    }
}
