package com.slecic.slecic_management.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.department.DepartmentRepository;
import com.slecic.slecic_management.employee.Employee;
import com.slecic.slecic_management.employee.EmployeeRepository;
import com.slecic.slecic_management.membership.MembershipRepository;
import com.slecic.slecic_management.project.Project;
import com.slecic.slecic_management.project.ProjectRepository;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import com.slecic.slecic_management.security.authorization.ProjectAccessService;
import com.slecic.slecic_management.security.authorization.TaskAccessService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

class TaskServiceTest {

    private TaskRepository tasks;
    private TaskStatusHistoryRepository history;
    private TaskAccessService access;
    private CurrentUserService current;
    private TaskService service;

    @BeforeEach
    void setUp() {
        tasks = mock(TaskRepository.class);
        history = mock(TaskStatusHistoryRepository.class);
        access = mock(TaskAccessService.class);
        current = mock(CurrentUserService.class);

        CurrentPrincipal principal = mock(CurrentPrincipal.class);
        when(principal.employeeId()).thenReturn(1L);
        when(principal.isOrganizationWide()).thenReturn(true);
        when(principal.roleCodes()).thenReturn(Set.of("GENERAL_MANAGER"));
        when(principal.departmentIds()).thenReturn(Set.of(0L));
        when(current.require()).thenReturn(principal);
        when(access.currentDepartmentIds(1L)).thenReturn(Set.of(10L));

        service = new TaskService(
            tasks,
            history,
            mock(DepartmentRepository.class),
            mock(EmployeeRepository.class),
            mock(ProjectRepository.class),
            mock(MembershipRepository.class),
            access,
            mock(ProjectAccessService.class),
            current,
            mock(SecurityAuditService.class)
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void listResolvesIdsViaGettersForLazyProxiesWithNullIdField() {
        // Simulate Hibernate lazy proxies whose public .id field is null while getId() returns the real ID.
        Department ownerDept = departmentProxy(10L);
        Department collabDept = departmentProxy(20L);
        Employee assignee = employeeProxy(101L);
        Employee lead = employeeProxy(101L);
        Employee approver = employeeProxy(202L);
        Project project = projectProxy(30L);

        Task task = new Task();
        task.id = 500L;
        task.code = "TSK-500";
        task.name = "Proxy task";
        task.project = project;
        task.ownerDepartment = ownerDept;
        task.collaboratingDepartments.add(collabDept);
        TaskAssignee link = new TaskAssignee();
        link.task = task;
        link.employee = assignee;
        task.assigneeLinks.add(link);
        task.taskLead = lead;
        task.approvedBy = approver;
        task.approvedAt = LocalDateTime.now();
        task.dueDate = LocalDate.now().plusDays(7);
        task.status = TaskStatus.COMPLETED;
        task.priority = TaskPriority.HIGH;
        task.active = true;

        when(tasks.findAll(any(Specification.class), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(task)));

        Page<TaskService.View> result = service.list(null, null, null, null, null, 0, 20);

        assertThat(result.getContent()).hasSize(1);
        TaskService.View view = result.getContent().getFirst();
        assertThat(view.id()).isEqualTo(500L);
        assertThat(view.projectId()).isEqualTo(30L);
        assertThat(view.ownerDepartmentId()).isEqualTo(10L);
        assertThat(view.collaboratingDepartmentIds()).containsExactly(20L);
        assertThat(view.assigneeEmployeeIds()).containsExactly(101L);
        assertThat(view.taskLeadEmployeeId()).isEqualTo(101L);
        assertThat(view.approvedByEmployeeId()).isEqualTo(202L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listHandlesOptionalNullRelationshipsAndEmptyCollections() {
        Department ownerDept = departmentProxy(10L);

        Task task = new Task();
        task.id = 501L;
        task.code = "TSK-501";
        task.name = "Standalone empty task";
        task.project = null;
        task.ownerDepartment = ownerDept;
        task.taskLead = null;
        task.approvedBy = null;
        task.status = TaskStatus.TODO;
        task.priority = TaskPriority.MEDIUM;
        task.active = true;

        when(tasks.findAll(any(Specification.class), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(task)));

        Page<TaskService.View> result = service.list(null, null, null, null, null, 0, 20);

        assertThat(result.getContent()).hasSize(1);
        TaskService.View view = result.getContent().getFirst();
        assertThat(view.projectId()).isNull();
        assertThat(view.ownerDepartmentId()).isEqualTo(10L);
        assertThat(view.collaboratingDepartmentIds()).isEmpty();
        assertThat(view.assigneeEmployeeIds()).isEmpty();
        assertThat(view.taskLeadEmployeeId()).isNull();
        assertThat(view.approvedByEmployeeId()).isNull();
    }

    @Test
    void historyUsesActorGetterForLazyProxy() {
        Task task = new Task();
        task.id = 502L;
        task.ownerDepartment = departmentProxy(10L);
        when(tasks.findDetailedById(502L)).thenReturn(java.util.Optional.of(task));

        TaskStatusHistory entry = new TaskStatusHistory();
        entry.task = task;
        entry.fromStatus = null;
        entry.toStatus = TaskStatus.TODO;
        entry.actor = employeeProxy(303L);
        entry.comment = "Task created";
        entry.changedAt = LocalDateTime.now();
        when(history.findByTaskIdOrderByChangedAtAscIdAsc(502L)).thenReturn(List.of(entry));

        List<TaskService.HistoryView> result = service.history(502L);
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().actorEmployeeId()).isEqualTo(303L);
    }

    private static Department departmentProxy(Long realId) {
        return new Department() {
            @Override
            public Long getId() {
                return realId;
            }
        };
    }

    private static Employee employeeProxy(Long realId) {
        return new Employee() {
            @Override
            public Long getId() {
                return realId;
            }
        };
    }

    private static Project projectProxy(Long realId) {
        return new Project() {
            @Override
            public Long getId() {
                return realId;
            }
        };
    }
}
