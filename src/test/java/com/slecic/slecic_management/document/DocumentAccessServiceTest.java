package com.slecic.slecic_management.document;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.slecic.slecic_management.employee.Employee;
import com.slecic.slecic_management.security.account.UserAccount;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import com.slecic.slecic_management.security.authorization.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

class DocumentAccessServiceTest {
    @Test
    void uploaderCanReadTheirDocumentWithoutDepartmentWideGrant() {
        CurrentUserService current = mock(CurrentUserService.class);
        CurrentPrincipal owner = principal(10L, 20L, "EMPLOYEE", Set.of());
        when(current.require()).thenReturn(owner);
        DocumentAccessService access = service(current);
        Document document = document(10L, 20L);

        assertDoesNotThrow(() -> access.assertCanView(document));
    }

    @Test
    void coworkerAndSystemAdministratorCannotReadUnsharedDocument() {
        CurrentUserService current = mock(CurrentUserService.class);
        CurrentPrincipal coworker = principal(11L, 21L, "EMPLOYEE", Set.of("DOCUMENT_VIEW"));
        when(current.require()).thenReturn(coworker);
        DocumentAccessService access = service(current);
        Document document = document(10L, 20L);
        assertThrows(AccessDeniedException.class, () -> access.assertCanView(document));

        when(current.require()).thenReturn(principal(12L, 22L, "SYSTEM_ADMIN", Set.of()));
        assertThrows(AccessDeniedException.class, () -> access.assertCanView(document));
    }

    private DocumentAccessService service(CurrentUserService current) {
        DocumentShareRepository shares = mock(DocumentShareRepository.class);
        when(shares.existsByDocumentIdAndEmployeeIdAndPermission(any(), any(), any())).thenReturn(false);
        DocumentLinkRepository links = mock(DocumentLinkRepository.class);
        when(links.findByDocumentId(any())).thenReturn(List.of());
        return new DocumentAccessService(current, shares, links, mock(com.slecic.slecic_management.project.ProjectRepository.class),
            mock(com.slecic.slecic_management.task.TaskRepository.class), mock(ProjectAccessService.class), mock(TaskAccessService.class),
            mock(com.slecic.slecic_management.department.DepartmentRepository.class), mock(com.slecic.slecic_management.employee.EmployeeRepository.class), mock(EmployeeAccessService.class));
    }

    private CurrentPrincipal principal(Long accountId, Long employeeId, String roleCode, Set<String> permissions) {
        UserAccount account = new UserAccount(); account.id = accountId; account.email = "test@example.org";
        account.passwordHash = "unused"; account.accountStatus = com.slecic.slecic_management.security.account.AccountStatus.ACTIVE;
        account.employee = new Employee(); account.employee.id = employeeId;
        account.employee.employmentStatus = com.slecic.slecic_management.employee.EmploymentStatus.ACTIVE;
        com.slecic.slecic_management.security.role.SystemRole role = new com.slecic.slecic_management.security.role.SystemRole();
        role.code = roleCode;
        role.rolePermissions = permissions.stream().map(code -> {
            var permission = new com.slecic.slecic_management.security.permission.Permission(); permission.code = code;
            var mapping = new com.slecic.slecic_management.security.role.RolePermission(); mapping.permission = permission; return mapping;
        }).toList();
        var assignment = new com.slecic.slecic_management.security.assignment.EmployeeRoleAssignment(); assignment.role = role;
        return new CurrentPrincipal(account, List.of(assignment), Set.of());
    }

    private Document document(Long uploaderId, Long ownerId) {
        Document d = new Document(); d.id = 55L; d.status = DocumentStatus.ACTIVE;
        d.uploadedBy = new UserAccount(); d.uploadedBy.id = uploaderId;
        d.owner = new Employee(); d.owner.id = ownerId;
        return d;
    }
}
