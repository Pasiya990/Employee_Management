package com.slecic.slecic_management.project;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.slecic.slecic_management.common.exception.InvalidOperation;
import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.department.DepartmentRepository;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.auth.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.EmployeeRoleAssignment;
import com.slecic.slecic_management.security.role.SystemRole;
import com.slecic.slecic_management.security.authorization.ProjectAccessService;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

class ProjectServiceTest {

    private ProjectRepository projects;
    private DepartmentRepository departments;
    private ProjectAccessService access;
    private CurrentUserService current;
    private SecurityAuditService audit;
    private ProjectService service;

    @BeforeEach
    void setUp() {
        projects = mock(ProjectRepository.class);
        departments = mock(DepartmentRepository.class);
        access = mock(ProjectAccessService.class);
        current = mock(CurrentUserService.class);
        audit = mock(SecurityAuditService.class);
        service = new ProjectService(projects, departments, access, current, audit);
        UserAccount account = new UserAccount();
        account.id = 88L;
        account.employee = new com.slecic.slecic_management.employee.Employee();
        account.employee.id = 12L;
        account.employee.employmentStatus = com.slecic.slecic_management.employee.EmploymentStatus.ACTIVE;
        account.email = "manager@example.org";
        account.passwordHash = "hash";
        account.accountStatus = AccountStatus.ACTIVE;
        SystemRole role = new SystemRole();
        role.code = "GENERAL_MANAGER";
        role.rolePermissions = List.of();
        EmployeeRoleAssignment assignment = new EmployeeRoleAssignment();
        assignment.role = role;
        when(current.require()).thenReturn(new CurrentPrincipal(account, List.of(assignment), Set.of()));
    }

    @Test
    void createPersistsOwnerAndAllParticipantsAndAudits() throws Exception {
        Department owner = department(1L, "OPS");
        Department participant = department(2L, "FIN");
        when(departments.findById(1L)).thenReturn(Optional.of(owner));
        when(departments.findById(2L)).thenReturn(Optional.of(participant));
        when(projects.saveAndFlush(any())).thenAnswer(invocation -> {
            Project project = invocation.getArgument(0);
            project.id = 40L;
            return project;
        });
        var request = request(Set.of(1L, 2L));

        ProjectService.View created = service.create(request);

        assertEquals(40L, created.id());
        assertEquals(1L, created.ownerDepartmentId());
        assertEquals(2, created.participatingDepartments().size());
        verify(audit).record("PROJECT_CREATED", 88L, null, null,
            "projectId=40;code=PR-40;ownerDepartmentId=1");
        assertNotNull(ProjectService.class.getMethod("create", ProjectService.CreateRequest.class)
            .getAnnotation(Transactional.class));
    }

    @Test
    void creationRejectsOwnerMissingFromParticipantsBeforePersisting() {
        assertThrows(InvalidOperation.class, () -> service.create(request(Set.of(2L))));
        verify(projects, never()).saveAndFlush(any());
    }

    @Test
    void statusTransitionAndDepartmentChangesAreAudited() {
        Project project = project();
        when(projects.findDetailedById(40L)).thenReturn(Optional.of(project));
        when(projects.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        ProjectService.View changed = service.changeStatus(40L, ProjectStatus.ON_HOLD, null);
        assertEquals(ProjectStatus.ON_HOLD, changed.status());
        verify(audit).record("PROJECT_STATUS_CHANGED", 88L, null, null,
            "projectId=40;from=ACTIVE;to=ON_HOLD");

        Department finance = department(2L, "FIN");
        when(departments.findById(1L)).thenReturn(Optional.of(department(1L, "OPS")));
        when(departments.findById(2L)).thenReturn(Optional.of(finance));
        service.setDepartments(40L, new ProjectService.DepartmentRequest(Set.of(1L, 2L)));
        verify(audit).record("PROJECT_DEPARTMENT_ADDED", 88L, null, null, "projectId=40;departmentId=2");
    }

    @Test
    void participantRemovalIsAuditedAndOwnerCannotBeRemoved() {
        Project project = project();
        Department finance = department(2L, "FIN");
        when(departments.findById(1L)).thenReturn(Optional.of(department(1L, "OPS")));
        project.participatingDepartments.add(finance);
        when(projects.findDetailedById(40L)).thenReturn(Optional.of(project));
        when(projects.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.setDepartments(40L, new ProjectService.DepartmentRequest(Set.of(1L)));
        verify(audit).record("PROJECT_DEPARTMENT_REMOVED", 88L, null, null,
            "projectId=40;departmentId=2");

        assertThrows(InvalidOperation.class,
            () -> service.setDepartments(40L, new ProjectService.DepartmentRequest(Set.of(2L))));
        verify(audit, never()).record(eq("PROJECT_DEPARTMENT_REMOVED"), any(), any(), any(),
            contains("departmentId=1"));
    }

    @Test
    void invalidStatusTransitionIsRejected() {
        Project project = project();
        project.status = ProjectStatus.COMPLETED;
        project.actualCompletionDate = LocalDate.of(2025, 1, 2);
        when(projects.findDetailedById(40L)).thenReturn(Optional.of(project));

        assertThrows(InvalidOperation.class, () -> service.changeStatus(40L, ProjectStatus.ACTIVE, null));
        verify(projects, never()).save(any());
    }

    @Test
    void listingPassesSearchFiltersAndPaginationToRepository() {
        when(access.visibleDepartmentIds()).thenReturn(Set.of());
        when(access.organizationWide()).thenReturn(true);
        when(projects.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        Page<ProjectService.View> result = service.list("renewal", ProjectStatus.ACTIVE, 2L, 1, 5);

        assertTrue(result.isEmpty());
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(projects).findAll(any(Specification.class), pageable.capture());
        assertEquals(1, pageable.getValue().getPageNumber());
        assertEquals(5, pageable.getValue().getPageSize());
    }

    @Test
    void updateAndDeactivationAreAudited() {
        Project project = project();
        when(projects.findDetailedById(40L)).thenReturn(Optional.of(project));
        when(projects.existsByCodeIgnoreCaseAndIdNot("PR-40-UPDATED", 40L)).thenReturn(false);
        when(departments.findById(1L)).thenReturn(Optional.of(department(1L, "OPS")));
        when(projects.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.update(40L, new ProjectService.UpdateRequest("Updated", "PR-40-UPDATED", null,
            "New objective", 1L, project.startDate, project.expectedEndDate, null));
        service.deactivate(40L);

        verify(audit).record(eq("PROJECT_UPDATED"), eq(88L), isNull(), isNull(), contains("code=PR-40-UPDATED"));
        verify(audit).record("PROJECT_DEACTIVATED", 88L, null, null,
            "projectId=40;status=ACTIVE");
    }

    @Test
    void failedCreationDoesNotWriteAuditAndTransactionalBoundaryIsPresent() throws Exception {
        when(departments.findById(1L)).thenReturn(Optional.of(department(1L, "OPS")));
        when(projects.saveAndFlush(any())).thenThrow(new IllegalStateException("join write failed"));

        assertThrows(IllegalStateException.class, () -> service.create(request(Set.of(1L))));
        verify(audit, never()).record(eq("PROJECT_CREATED"), any(), any(), any(), any());
        assertNotNull(ProjectService.class.getMethod("create", ProjectService.CreateRequest.class)
            .getAnnotation(Transactional.class));
    }

    private static ProjectService.CreateRequest request(Set<Long> departments) {
        return new ProjectService.CreateRequest("Project 40", "PR-40", null, "Goal", 1L,
            departments, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31), null,
            ProjectStatus.PLANNED);
    }

    private static Project project() {
        Project project = new Project();
        project.id = 40L;
        project.name = "Project 40";
        project.code = "PR-40";
        project.ownerDepartment = department(1L, "OPS");
        project.participatingDepartments = new LinkedHashSet<>(Set.of(project.ownerDepartment));
        project.startDate = LocalDate.of(2025, 1, 1);
        project.expectedEndDate = LocalDate.of(2025, 12, 31);
        project.status = ProjectStatus.ACTIVE;
        return project;
    }

    private static Department department(Long id, String code) {
        Department department = new Department();
        department.id = id;
        department.code = code;
        department.name = code;
        department.active = true;
        return department;
    }
}
