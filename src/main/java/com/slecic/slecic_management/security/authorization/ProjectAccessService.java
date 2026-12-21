package com.slecic.slecic_management.security.authorization;

import com.slecic.slecic_management.membership.MembershipRepository;
import com.slecic.slecic_management.project.Project;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class ProjectAccessService {

    private final CurrentUserService current;
    private final MembershipRepository memberships;

    public ProjectAccessService(CurrentUserService current, MembershipRepository memberships) {
        this.current = current;
        this.memberships = memberships;
    }

    public boolean organizationWide() {
        return current.require().isOrganizationWide();
    }

    public Set<Long> visibleDepartmentIds() {
        CurrentPrincipal principal = current.require();
        if (principal.roleCodes().contains("DEPARTMENT_HEAD")) {
            return principal.departmentIds().stream().filter(id -> id != 0L).collect(Collectors.toUnmodifiableSet());
        }
        if (principal.employeeId() == null) return Set.of();
        return memberships.findByEmployeeIdAndEndDateIsNull(principal.employeeId()).stream()
            .map(membership -> membership.department.id)
            .filter(java.util.Objects::nonNull)
            .collect(Collectors.toUnmodifiableSet());
    }

    public void assertCanView(Project project) {
        CurrentPrincipal principal = current.require();
        if (principal.isOrganizationWide()) return;
        Set<Long> visible = visibleDepartmentIds();
        boolean permitted = project.ownerDepartment != null && visible.contains(project.ownerDepartment.id)
            || project.participatingDepartments.stream()
            .anyMatch(department -> visible.contains(department.id));
        if (!permitted) throw new AccessDeniedException("Access denied");
    }

    public void assertCanManage(Project project) {
        CurrentPrincipal principal = current.require();
        if (principal.isOrganizationWide()) return;
        if (!principal.roleCodes().contains("DEPARTMENT_HEAD")) throw new AccessDeniedException("Access denied");
        Set<Long> scope = visibleDepartmentIds();
        boolean permitted = project.ownerDepartment != null && scope.contains(project.ownerDepartment.id)
            || project.participatingDepartments.stream()
            .anyMatch(department -> scope.contains(department.id));
        if (!permitted) throw new AccessDeniedException("Access denied");
    }

    public void assertCanManageDepartments(Set<Long> departmentIds) {
        CurrentPrincipal principal = current.require();
        if (principal.isOrganizationWide()) return;
        if (!principal.roleCodes().contains("DEPARTMENT_HEAD") ||
            !visibleDepartmentIds().containsAll(departmentIds)) {
            throw new AccessDeniedException("Access denied");
        }
    }
}
