package com.slecic.slecic_management.security.authorization;

import com.slecic.slecic_management.security.auth.*;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class DepartmentAccessService {

    private final CurrentUserService current;
    private final EmployeeAccessService employees;

    public DepartmentAccessService(CurrentUserService c, EmployeeAccessService e) {
        current = c;
        employees = e;
    }

    public boolean organizationWide() {
        return current.require().isOrganizationWide();
    }

    public Set<Long> permittedDepartments() {
        return employees.permittedDepartments();
    }

    public void requireView() {
        if (
            !current.require().permissionCodes().contains("DEPARTMENT_VIEW")
        ) throw new org.springframework.security.access.AccessDeniedException("Access denied");
    }

    public void assertCanAccess(Long id) {
        requireView();
        if (organizationWide()) return;
        if (
            !permittedDepartments().contains(id)
        ) throw new org.springframework.security.access.AccessDeniedException("Access denied");
    }
}
