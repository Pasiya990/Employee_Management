package com.slecic.slecic_management.project;

import static org.junit.jupiter.api.Assertions.*;

import com.slecic.slecic_management.department.*;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.organization.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.EmployeeRoleAssignment;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.role.SystemRole;
import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.task.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Testcontainers(disabledWithoutDocker = true)
class ProjectPersistenceIntegrationTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("slecic_integration")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired ProjectService projects;
    @Autowired ProjectRepository projectRepository;
    @Autowired OrganizationRepository organizations;
    @Autowired DepartmentRepository departments;
    @Autowired EmployeeRepository employees;
    @Autowired UserAccountRepository accounts;
    @Autowired MembershipRepository memberships;
    @Autowired TaskService tasks;
    @Autowired TaskRepository taskRepository;
    @Autowired TaskStatusHistoryRepository taskHistory;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;

    private String suffix;
    private Department owner;
    private Department partner;
    private UserAccount actor;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        Organization organization = new Organization();
        organization.name = "Integration " + suffix;
        organization.code = "IT-" + suffix;
        organization = organizations.saveAndFlush(organization);
        owner = department(organization, "OPS-" + suffix);
        partner = department(organization, "FIN-" + suffix);
        owner = departments.saveAndFlush(owner);
        partner = departments.saveAndFlush(partner);
        Employee employee = new Employee();
        employee.employeeNumber = "EI-" + suffix;
        employee.firstName = "Test";
        employee.lastName = "Manager";
        employee.email = "integration-" + suffix.toLowerCase(Locale.ROOT) + "@example.org";
        employee.employmentStatus = EmploymentStatus.ACTIVE;
        employee.dateJoined = LocalDate.of(2020, 1, 1);
        employee = employees.saveAndFlush(employee);
        EmployeeDepartmentMembership membership = new EmployeeDepartmentMembership();
        membership.employee = employee;
        membership.department = owner;
        membership.startDate = LocalDate.of(2020, 1, 1);
        memberships.saveAndFlush(membership);
        actor = new UserAccount();
        actor.employee = employee;
        actor.email = employee.email;
        actor.passwordHash = "not-used-in-integration-test";
        actor.accountStatus = AccountStatus.ACTIVE;
        actor = accounts.saveAndFlush(actor);
        authenticate(actor);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM information_schema.table_constraints " +
                "WHERE constraint_schema = DATABASE() AND table_name = 'project_departments' " +
                "AND constraint_name = 'ck_test_fail_project_link'", Integer.class);
        if (count != null && count > 0) {
            jdbc.execute("ALTER TABLE project_departments DROP CHECK ck_test_fail_project_link");
        }
        Integer taskConstraint = jdbc.queryForObject(
            "SELECT COUNT(*) FROM information_schema.table_constraints " +
                "WHERE constraint_schema = DATABASE() AND table_name = 'task_collaborating_departments' " +
                "AND constraint_name = 'ck_test_fail_task_link'", Integer.class);
        if (taskConstraint != null && taskConstraint > 0) {
            jdbc.execute("ALTER TABLE task_collaborating_departments DROP CHECK ck_test_fail_task_link");
        }
    }

    @Test
    void projectPersistsWithOwnerAndMultipleParticipatingDepartments() {
        ProjectService.View created = projects.create(request("CREATE", Set.of(owner.id, partner.id)));

        Project persisted = projectRepository.findDetailedById(created.id()).orElseThrow();
        assertEquals(owner.id, persisted.ownerDepartment.id);
        assertFalse(persisted.participatingDepartments.stream().anyMatch(d -> d.id.equals(owner.id)));
        assertTrue(persisted.participatingDepartments.stream().anyMatch(d -> d.id.equals(partner.id)));
        assertEquals(1, jdbc.queryForObject(
            "SELECT COUNT(*) FROM project_departments WHERE project_id = ?", Integer.class, created.id()));
        assertTrue(created.participatingDepartments().stream().anyMatch(d -> d.id().equals(owner.id)));
    }

    @Test
    void searchStatusDepartmentFilterAndPaginationUsePersistedRows() {
        projects.create(request("SEARCH-A", Set.of(owner.id)));
        ProjectService.View second = projects.create(request("SEARCH-B", Set.of(owner.id, partner.id)));
        projects.changeStatus(second.id(), ProjectStatus.ACTIVE, null);

        var searched = projects.list("SEARCH-B", ProjectStatus.ACTIVE, partner.id, 0, 1);
        assertEquals(1, searched.getTotalElements());
        assertEquals(second.id(), searched.getContent().getFirst().id());
        assertTrue(projects.list(null, ProjectStatus.PLANNED, partner.id, 0, 10).isEmpty());
        assertEquals(1, projects.list("SEARCH", null, null, 0, 1).getContent().size());
        assertEquals(2, projects.list("SEARCH", null, null, 0, 1).getTotalElements());
    }

    @Test
    void updatesAndLifecycleStatusPersist() {
        ProjectService.View created = projects.create(request("UPDATE", Set.of(owner.id)));
        projects.update(created.id(), new ProjectService.UpdateRequest("Updated project", "P-UPDATE-" + suffix,
            "description", "objectives", owner.id, LocalDate.of(2025, 2, 1),
            LocalDate.of(2025, 12, 1), null));
        projects.changeStatus(created.id(), ProjectStatus.ACTIVE, null);

        Project persisted = projectRepository.findById(created.id()).orElseThrow();
        assertEquals("Updated project", persisted.name);
        assertEquals(ProjectStatus.ACTIVE, persisted.status);
        assertEquals(LocalDate.of(2025, 2, 1), persisted.startDate);
    }

    @Test
    void failureWritingDepartmentParticipationRollsBackProjectInsert() {
        jdbc.execute("ALTER TABLE project_departments ADD CONSTRAINT ck_test_fail_project_link " +
            "CHECK (department_id <> " + partner.id + ")");
        String code = "P-ROLLBACK-" + suffix;

        assertThrows(RuntimeException.class, () -> projects.create(request(code, Set.of(owner.id, partner.id))));

        assertFalse(projectRepository.existsByCodeIgnoreCase(code));
    }

    @Test
    void failureWritingAuditRollsBackProjectAndParticipation() {
        String code = "P-AUDIT-ROLLBACK-" + suffix;
        authenticateWithAccountId(Long.MAX_VALUE);
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        assertThrows(RuntimeException.class, () -> tx.executeWithoutResult(status ->
            projects.create(request(code, Set.of(owner.id, partner.id)))));

        assertFalse(projectRepository.existsByCodeIgnoreCase(code));
    }

    @Test
    void taskPersistsOperationalAndProjectLinkedWithAssigneesAndLead() {
        ProjectService.View project = projects.create(request("TASK-PROJECT", Set.of(owner.id, partner.id)));
        TaskService.View created = tasks.create(taskRequest("PROJECT", project.id(), Set.of(partner.id), Set.of(actor.employee.id)));

        Task persisted = taskRepository.findDetailedById(created.id()).orElseThrow();
        assertEquals(project.id(), persisted.project.id);
        assertEquals(owner.id, persisted.ownerDepartment.id);
        assertEquals(actor.employee.id, persisted.taskLead.id);
        assertEquals(Set.of(actor.employee.id), created.assigneeEmployeeIds());
        assertTrue(persisted.collaboratingDepartments.stream().anyMatch(d -> d.id.equals(partner.id)));

        TaskService.View operational = tasks.create(taskRequest("OPS", null, Set.of(), Set.of(actor.employee.id)));
        assertNull(taskRepository.findById(operational.id()).orElseThrow().project);
    }

    @Test
    void taskLifecycleRequiresOwningDepartmentHeadApprovalAndStoresHistory() {
        TaskService.View created = tasks.create(taskRequest("APPROVAL", null, Set.of(), Set.of(actor.employee.id)));
        tasks.changeStatus(created.id(), TaskStatus.IN_PROGRESS, "Started");
        tasks.submitForReview(created.id(), "Ready for approval");

        authenticateAsDepartmentHead(actor, owner);
        TaskService.View completed = tasks.approve(created.id(), "Accepted");

        assertEquals(TaskStatus.COMPLETED, completed.status());
        assertEquals(actor.employee.id, completed.approvedByEmployeeId());
        assertEquals(List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW, TaskStatus.COMPLETED),
            taskHistory.findByTaskIdOrderByChangedAtAscIdAsc(created.id()).stream().map(h -> h.toStatus).toList());
    }

    @Test
    void failingCrossDepartmentParticipationRollsBackTaskCreation() {
        jdbc.execute("ALTER TABLE task_collaborating_departments ADD CONSTRAINT ck_test_fail_task_link " +
            "CHECK (department_id <> " + partner.id + ")");
        String code = "T-ROLLBACK-" + suffix;

        assertThrows(RuntimeException.class, () -> tasks.create(taskRequest(code, null, Set.of(partner.id), Set.of(actor.employee.id))));

        assertFalse(taskRepository.existsByCodeIgnoreCase(code));
    }

    private ProjectService.CreateRequest request(String codePart, Set<Long> participants) {
        return new ProjectService.CreateRequest("Project " + codePart, "P-" + codePart + "-" + suffix,
            null, "Integration objective", owner.id, participants, LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 12, 31), null, ProjectStatus.PLANNED);
    }

    private void authenticate(UserAccount account) {
        CurrentPrincipal principal = principal(account);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private void authenticateWithAccountId(Long accountId) {
        UserAccount invalid = new UserAccount();
        invalid.id = accountId;
        invalid.employee = actor.employee;
        invalid.email = actor.email;
        invalid.passwordHash = actor.passwordHash;
        invalid.accountStatus = actor.accountStatus;
        authenticate(invalid);
    }

    private void authenticateAsDepartmentHead(UserAccount account, Department scope) {
        SystemRole role = new SystemRole();
        role.code = "DEPARTMENT_HEAD";
        role.rolePermissions = List.of();
        EmployeeRoleAssignment assignment = new EmployeeRoleAssignment();
        assignment.role = role;
        assignment.department = scope;
        CurrentPrincipal principal = new CurrentPrincipal(account, List.of(assignment), Set.of(scope.id));
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private TaskService.CreateRequest taskRequest(String codePart, Long projectId,
        Set<Long> collaborators, Set<Long> assigneeIds) {
        return new TaskService.CreateRequest("T-" + codePart + "-" + suffix,
            "Task " + codePart, "Integration task", projectId, owner.id, collaborators,
            assigneeIds, assigneeIds.stream().findFirst().orElse(null), LocalDate.of(2025, 6, 1),
            TaskPriority.HIGH);
    }

    private static CurrentPrincipal principal(UserAccount account) {
        SystemRole role = new SystemRole();
        role.code = "GENERAL_MANAGER";
        role.rolePermissions = List.of();
        EmployeeRoleAssignment assignment = new EmployeeRoleAssignment();
        assignment.role = role;
        return new CurrentPrincipal(account, List.of(assignment), Set.of());
    }

    private static Department department(Organization organization, String code) {
        Department department = new Department();
        department.organization = organization;
        department.name = "Department " + code;
        department.code = code;
        department.active = true;
        return department;
    }
}
