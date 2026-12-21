package com.slecic.slecic_management.performance;

import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import java.util.Objects;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class PerformanceAccessService {
    private final CurrentUserService current;
    public PerformanceAccessService(CurrentUserService current) { this.current = current; }

    public CurrentPrincipal principal() { return current.require(); }

    public void requirePermission(String code) {
        if (!principal().permissionCodes().contains(code)) throw denied();
    }

    public void assertCanManagePeriods() {
        CurrentPrincipal p = principal();
        if (!p.permissionCodes().contains("PERFORMANCE_MANAGE") || !p.isOrganizationWide()) throw denied();
    }

    public void assertCanCreateReview(Long departmentId) {
        CurrentPrincipal p = principal();
        if (p.isOrganizationWide() && p.permissionCodes().contains("PERFORMANCE_EVALUATE")) return;
        if (p.permissionCodes().contains("PERFORMANCE_EVALUATE") && p.roleCodes().contains("DEPARTMENT_HEAD") && p.departmentIds().contains(departmentId)) return;
        throw denied();
    }

    public void assertCanView(PerformanceReview review) {
        CurrentPrincipal p = principal();
        if (!p.permissionCodes().contains("PERFORMANCE_VIEW")) throw denied();
        if (p.employeeId() != null && Objects.equals(p.employeeId(), review.employee.getId())) return;
        if (p.isOrganizationWide()) return;
        if (p.roleCodes().contains("DEPARTMENT_HEAD") && p.departmentIds().contains(review.department.id)) return;
        throw denied();
    }

    public void assertCanSelfAssess(PerformanceReview review) {
        CurrentPrincipal p = principal();
        if (!p.permissionCodes().contains("PERFORMANCE_SELF_ASSESS") || p.employeeId() == null ||
            !Objects.equals(p.employeeId(), review.employee.getId())) throw denied();
    }

    public void assertCanEvaluate(PerformanceReview review) {
        CurrentPrincipal p = principal();
        if (!p.permissionCodes().contains("PERFORMANCE_EVALUATE")) throw denied();
        if (p.isOrganizationWide()) return;
        if (p.roleCodes().contains("DEPARTMENT_HEAD") && p.departmentIds().contains(review.department.id)) return;
        throw denied();
    }

    public void assertCanApprove(PerformanceReview review) {
        CurrentPrincipal p = principal();
        if (!p.isOrganizationWide() || !p.permissionCodes().contains("PERFORMANCE_APPROVE")) throw denied();
    }

    public boolean canManageReview(PerformanceReview review) {
        try { assertCanEvaluate(review); return true; } catch (AccessDeniedException denied) { return false; }
    }

    private AccessDeniedException denied() { return new AccessDeniedException("Access denied"); }
}
