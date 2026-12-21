package com.slecic.slecic_management.security.authorization;

import com.slecic.slecic_management.common.exception.*;
import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.security.auth.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class EmployeeAccessService {

    private final CurrentUserService current;
    private final MembershipRepository memberships;

    public EmployeeAccessService(CurrentUserService c, MembershipRepository m) {
        current = c;
        memberships = m;
    }

    public void requireEmployeeView() {
        if (
            !current.require().permissionCodes().contains("EMPLOYEE_VIEW")
        ) throw new org.springframework.security.access.AccessDeniedException("Access denied");
    }

    public boolean organizationWide() {
        return current.require().isOrganizationWide();
    }

    public Set<Long> permittedDepartments() {
        CurrentPrincipal p = current.require();
        return p
            .departmentIds()
            .stream()
            .filter(id -> id != 0L)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public boolean departmentHeadScoped() {
        CurrentPrincipal principal = current.require();
        return principal.roleCodes().contains("DEPARTMENT_HEAD");
    }

    public boolean canListDepartmentCoworkers() {
        CurrentPrincipal principal = current.require();
        return principal.isOrganizationWide() || principal.roleCodes().contains("DEPARTMENT_HEAD");
    }

    public Long ownEmployeeId() {
        return current.require().employeeId();
    }

    public void assertCanView(Long targetEmployeeId) {
        CurrentPrincipal p = current.require();
        if (targetEmployeeId == null || p.employeeId() == null) {
            throw new org.springframework.security.access.AccessDeniedException("Access denied");
        }
        if (
            !p.permissionCodes().contains("EMPLOYEE_VIEW")
        ) throw new org.springframework.security.access.AccessDeniedException("Access denied");
        if (p.isOrganizationWide() || p.employeeId().equals(targetEmployeeId)) return;
        Set<Long> deptIds = p.roleCodes().contains("DEPARTMENT_HEAD")
            ? permittedDepartments()
            : Set.of();
        boolean allowed = memberships
            .findByEmployeeIdAndEndDateIsNull(targetEmployeeId)
            .stream()
            .anyMatch(m -> deptIds.contains(m.department.id));
        if (!allowed) throw new org.springframework.security.access.AccessDeniedException(
            "Access denied"
        );
    }

    public void assertCanManageDepartment(Long departmentId) {
        CurrentPrincipal p = current.require();
        if (p.isOrganizationWide()) return;
        if (
            !permittedDepartments().contains(departmentId)
        ) throw new org.springframework.security.access.AccessDeniedException("Access denied");
    }
}
