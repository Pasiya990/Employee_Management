package com.slecic.slecic_management.security.authorization;

import com.slecic.slecic_management.membership.MembershipRepository;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import com.slecic.slecic_management.task.Task;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class TaskAccessService {

    private final CurrentUserService current;
    private final MembershipRepository memberships;

    public TaskAccessService(CurrentUserService current, MembershipRepository memberships) {
        this.current = current;
        this.memberships = memberships;
    }

    public Set<Long> currentDepartmentIds(Long employeeId) {
        if (employeeId == null) return Set.of();
        return memberships.findByEmployeeIdAndEndDateIsNull(employeeId).stream()
            .map(membership -> membership.department.id)
            .filter(Objects::nonNull)
            .collect(Collectors.toUnmodifiableSet());
    }

    public void assertCanView(Task task) {
        CurrentPrincipal principal = current.require();
        if (principal.isOrganizationWide()) return;
        Set<Long> scope = taskDepartments(task);
        boolean departmentHead = principal.roleCodes().contains("DEPARTMENT_HEAD") &&
            taskDepartments(task).stream().anyMatch(principal.departmentIds()::contains);
        boolean directParticipant = principal.employeeId() != null &&
            (Objects.equals(task.taskLead == null ? null : task.taskLead.id, principal.employeeId()) ||
                task.assigneeLinks.stream().anyMatch(a -> a.employee.id.equals(principal.employeeId())));
        boolean currentMember = currentDepartmentIds(principal.employeeId()).stream().anyMatch(scope::contains);
        if (!departmentHead && !directParticipant && !currentMember) throw new AccessDeniedException("Access denied");
    }

    public void assertCanManage(Task task) {
        CurrentPrincipal principal = current.require();
        if (principal.isOrganizationWide()) return;
        if (!principal.roleCodes().contains("DEPARTMENT_HEAD") ||
            !principal.departmentIds().contains(task.ownerDepartment.id)) {
            throw new AccessDeniedException("Access denied");
        }
    }

    public void assertCanApprove(Task task) {
        CurrentPrincipal principal = current.require();
        if (!principal.roleCodes().contains("DEPARTMENT_HEAD") ||
            !principal.departmentIds().contains(task.ownerDepartment.id)) {
            throw new AccessDeniedException("Only the owning Department Head can approve task completion");
        }
    }

    public void assertCanSubmit(Task task) {
        Long employeeId = current.require().employeeId();
        if (employeeId == null || !(Objects.equals(task.taskLead == null ? null : task.taskLead.id, employeeId) ||
            task.assigneeLinks.stream().anyMatch(a -> a.employee.id.equals(employeeId)))) {
            throw new AccessDeniedException("Only a task assignee or lead may submit it for review");
        }
    }

    public Set<Long> taskDepartments(Task task) {
        Set<Long> result = new HashSet<>();
        result.add(task.ownerDepartment.id);
        task.collaboratingDepartments.stream().map(department -> department.id).forEach(result::add);
        return Set.copyOf(result);
    }
}
