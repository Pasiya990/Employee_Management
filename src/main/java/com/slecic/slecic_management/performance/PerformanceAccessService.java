
package com.slecic.slecic_management.performance;

import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import java.util.Objects;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class PerformanceAccessService {

    private final CurrentUserService current;

    public PerformanceAccessService(CurrentUserService current) {
        this.current = current;
    }

    public CurrentPrincipal principal() {
        return current.require();
    }

    public void requirePermission(String code) {
        CurrentPrincipal p = principal();

        if (code == null || !p.permissionCodes().contains(code)) {
            throw denied();
        }
    }

    public void assertCanManagePeriods() {
        CurrentPrincipal p = principal();

        if (!p.permissionCodes().contains("PERFORMANCE_MANAGE")
                || !p.isOrganizationWide()) {
            throw denied();
        }
    }

    public void assertCanCreateReview(Long departmentId) {
        CurrentPrincipal p = principal();

        if (p.isOrganizationWide()
                && p.permissionCodes().contains("PERFORMANCE_EVALUATE")) {
            return;
        }

        if (departmentId != null
                && p.permissionCodes().contains("PERFORMANCE_EVALUATE")
                && p.roleCodes().contains("DEPARTMENT_HEAD")
                && p.departmentIds().contains(departmentId)) {
            return;
        }

        throw denied();
    }

    public void assertCanView(PerformanceReview review) {
        CurrentPrincipal p = principal();

        if (!p.permissionCodes().contains("PERFORMANCE_VIEW")) {
            throw denied();
        }

        if (review == null || review.employee == null || review.department == null) {
            throw denied();
        }

        if (p.employeeId() != null
                && Objects.equals(p.employeeId(), review.employee.getId())) {
            return;
        }

        if (p.isOrganizationWide()) {
            return;
        }

        Long departmentId = review.department.id;

        if (departmentId != null
                && p.roleCodes().contains("DEPARTMENT_HEAD")
                && p.departmentIds().contains(departmentId)) {
            return;
        }

        throw denied();
    }

    public void assertCanSelfAssess(PerformanceReview review) {
        CurrentPrincipal p = principal();

        if (!p.permissionCodes().contains("PERFORMANCE_SELF_ASSESS")
                || p.employeeId() == null
                || review == null
                || review.employee == null
                || !Objects.equals(p.employeeId(), review.employee.getId())) {
            throw denied();
        }
    }

    public void assertCanEvaluate(PerformanceReview review) {
        CurrentPrincipal p = principal();

        if (!p.permissionCodes().contains("PERFORMANCE_EVALUATE")) {
            throw denied();
        }

        if (p.isOrganizationWide()) {
            return;
        }

        if (review == null || review.department == null) {
            throw denied();
        }

        Long departmentId = review.department.id;

        if (departmentId != null
                && p.roleCodes().contains("DEPARTMENT_HEAD")
                && p.departmentIds().contains(departmentId)) {
            return;
        }

        throw denied();
    }

    public void assertCanApprove(PerformanceReview review) {
        CurrentPrincipal p = principal();

        if (!p.isOrganizationWide()
                || !p.permissionCodes().contains("PERFORMANCE_APPROVE")) {
            throw denied();
        }
    }

    public boolean canManageReview(PerformanceReview review) {
        try {
            assertCanEvaluate(review);
            return true;
        } catch (AccessDeniedException denied) {
            return false;
        }
    }

    private AccessDeniedException denied() {
        return new AccessDeniedException("Access denied");
    }
}
