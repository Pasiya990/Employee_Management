package com.slecic.slecic_management.document;

import com.slecic.slecic_management.department.DepartmentRepository;
import com.slecic.slecic_management.employee.EmployeeRepository;
import com.slecic.slecic_management.project.ProjectRepository;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import com.slecic.slecic_management.security.authorization.ProjectAccessService;
import com.slecic.slecic_management.security.authorization.EmployeeAccessService;
import com.slecic.slecic_management.security.authorization.TaskAccessService;
import com.slecic.slecic_management.task.TaskRepository;
import java.util.List;
import java.util.Objects;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class DocumentAccessService {
    private final CurrentUserService current;
    private final DocumentShareRepository shares;
    private final DocumentLinkRepository links;
    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final ProjectAccessService projectAccess;
    private final TaskAccessService taskAccess;
    private final DepartmentRepository departments;
    private final EmployeeRepository employees;
    private final EmployeeAccessService employeeAccess;

    public DocumentAccessService(CurrentUserService current, DocumentShareRepository shares, DocumentLinkRepository links,
        ProjectRepository projects, TaskRepository tasks, ProjectAccessService projectAccess, TaskAccessService taskAccess,
        DepartmentRepository departments, EmployeeRepository employees, EmployeeAccessService employeeAccess) {
        this.current = current; this.shares = shares; this.links = links; this.projects = projects; this.tasks = tasks;
        this.projectAccess = projectAccess; this.taskAccess = taskAccess; this.departments = departments; this.employees = employees; this.employeeAccess = employeeAccess;
    }

    public void assertCanView(Document document) {
        CurrentPrincipal principal = current.require();
        boolean owner = owns(document, principal);
        boolean organizationViewer = principal.isOrganizationWide() && principal.permissionCodes().contains("DOCUMENT_VIEW");
        if (document.status != DocumentStatus.ACTIVE && !owner && !organizationViewer) throw denied();
        if (owner || organizationViewer ||
            hasAnyShare(document.id, principal.employeeId())) return;
        for (DocumentLink link : links.findByDocumentId(document.id)) {
            if (link.resourceType == DocumentResourceType.EMPLOYEE && principal.employeeId() != null && link.resourceId.equals(principal.employeeId())) return;
            if (link.resourceType == DocumentResourceType.DEPARTMENT && principal.roleCodes().contains("DEPARTMENT_HEAD") && principal.departmentIds().contains(link.resourceId)) return;
            if (link.resourceType == DocumentResourceType.PROJECT) {
                var project = projects.findById(link.resourceId).orElse(null);
                if (project != null) try { projectAccess.assertCanView(project); return; } catch (AccessDeniedException ignored) { }
            }
            if (link.resourceType == DocumentResourceType.TASK) {
                var task = tasks.findById(link.resourceId).orElse(null);
                if (task != null) try { taskAccess.assertCanView(task); return; } catch (AccessDeniedException ignored) { }
            }
        }
        throw denied();
    }

    public void assertCanUpdate(Document document) {
        CurrentPrincipal principal = current.require();
        if (document.status != DocumentStatus.ACTIVE) throw denied();
        if (owns(document, principal) || principal.employeeId() != null && shares.existsByDocumentIdAndEmployeeIdAndPermission(document.id, principal.employeeId(), DocumentPermission.UPDATE)) return;
        throw denied();
    }

    public void assertCanShare(Document document) {
        CurrentPrincipal principal = current.require();
        if (document.status != DocumentStatus.ACTIVE) throw denied();
        if (owns(document, principal) || principal.employeeId() != null && shares.existsByDocumentIdAndEmployeeIdAndPermission(document.id, principal.employeeId(), DocumentPermission.SHARE)) return;
        throw denied();
    }

    public void assertCanDeactivate(Document document) {
        CurrentPrincipal principal = current.require();
        if (owns(document, principal) || principal.isOrganizationWide() && principal.permissionCodes().contains("DOCUMENT_DELETE")) return;
        throw denied();
    }

    public void assertCanLink(DocumentResourceType type, Long id) {
        CurrentPrincipal principal = current.require();
        switch (type) {
            case EMPLOYEE -> {
                if (employees.findById(id).isEmpty()) throw denied();
                if (principal.isOrganizationWide()) return;
                employeeAccess.assertCanView(id);
            }
            case DEPARTMENT -> {
                if (departments.findById(id).isEmpty()) throw denied();
                if (principal.isOrganizationWide()) return;
                if (!principal.roleCodes().contains("DEPARTMENT_HEAD") || !principal.departmentIds().contains(id)) throw denied();
            }
            case PROJECT -> {
                var project = projects.findById(id).orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Access denied"));
                projectAccess.assertCanManage(project);
            }
            case TASK -> {
                var task = tasks.findById(id).orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Access denied"));
                taskAccess.assertCanManage(task);
            }
        }
    }

    public List<DocumentLink> links(Long documentId) { return links.findByDocumentId(documentId); }

    private boolean owns(Document document, CurrentPrincipal principal) {
        return document.uploadedBy != null && Objects.equals(document.uploadedBy.getId(), principal.accountId()) ||
            document.owner != null && Objects.equals(document.owner.getId(), principal.employeeId());
    }
    private boolean hasAnyShare(Long documentId, Long employeeId) {
        if (employeeId == null) return false;
        return shares.existsByDocumentIdAndEmployeeIdAndPermission(documentId, employeeId, DocumentPermission.READ) ||
            shares.existsByDocumentIdAndEmployeeIdAndPermission(documentId, employeeId, DocumentPermission.UPDATE) ||
            shares.existsByDocumentIdAndEmployeeIdAndPermission(documentId, employeeId, DocumentPermission.SHARE);
    }
    private AccessDeniedException denied() { return new AccessDeniedException("Access denied"); }
}
