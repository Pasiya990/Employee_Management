
package com.slecic.slecic_management.performance;

import static org.junit.jupiter.api.Assertions.*;

import com.slecic.slecic_management.common.exception.InvalidOperation;
import com.slecic.slecic_management.department.*;
import com.slecic.slecic_management.document.Document;
import com.slecic.slecic_management.document.DocumentRepository;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.organization.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.EmployeeRoleAssignment;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.permission.Permission;
import com.slecic.slecic_management.security.role.RolePermission;
import com.slecic.slecic_management.security.role.SystemRole;
import com.slecic.slecic_management.task.*;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Testcontainers(disabledWithoutDocker = true)
class PerformancePersistenceIntegrationTest {

    @Container
    static final MySQLContainer<?> MYSQL =
        new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("slecic_performance_it")
            .withUsername("test")
            .withPassword("test");

    @org.springframework.test.context.DynamicPropertySource
    static void properties(
        org.springframework.test.context.DynamicPropertyRegistry registry
    ) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add(
            "spring.datasource.driver-class-name",
            MYSQL::getDriverClassName
        );
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    PerformanceService performance;

    @Autowired
    EmployeeRepository employees;

    @Autowired
    DepartmentRepository departments;

    @Autowired
    OrganizationRepository organizations;

    @Autowired
    UserAccountRepository accounts;

    @Autowired
    MembershipRepository memberships;

    @Autowired
    TaskRepository tasks;

    @Autowired
    DocumentRepository documents;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Autowired
    PerformanceReviewRepository reviews;

    @Autowired
    PerformanceAccessService performanceAccess;

    @Autowired
    ReviewPeriodRepository reviewPeriods;

    private String suffix;

    private Department department;
    private Department otherDepartment;

    private Employee managerEmployee;
    private Employee employee;
    private Employee outsiderEmployee;

    private UserAccount managerAccount;
    private UserAccount employeeAccount;
    private UserAccount outsiderAccount;

    private Long periodId;
    private Long criterionDelivery;
    private Long criterionQuality;

    @BeforeEach
    void setup() {

        suffix = UUID.randomUUID()
            .toString()
            .substring(0, 8)
            .toUpperCase(Locale.ROOT);

        Organization org = new Organization();
        org.name = "Performance " + suffix;
        org.code = "PERF-" + suffix;
        org = organizations.saveAndFlush(org);

        department = department(org, "OPS-" + suffix);
        otherDepartment = department(org, "FIN-" + suffix);

        managerEmployee = employee(
            "PM-" + suffix,
            "manager-" + suffix.toLowerCase(Locale.ROOT) + "@example.org"
        );

        employee = employee(
            "PE-" + suffix,
            "employee-" + suffix.toLowerCase(Locale.ROOT) + "@example.org"
        );

        outsiderEmployee = employee(
            "PO-" + suffix,
            "outsider-" + suffix.toLowerCase(Locale.ROOT) + "@example.org"
        );

        membership(managerEmployee, department);
        membership(employee, department);
        membership(outsiderEmployee, otherDepartment);

        managerAccount = account(managerEmployee);
        employeeAccount = account(employee);
        outsiderAccount = account(outsiderEmployee);

        authenticate(
            managerAccount,
            "GENERAL_MANAGER",
            globalPermissions()
        );

        PerformanceService.PeriodView period =
            performance.createPeriod(
                new PerformanceService.PeriodRequest(
                    "Period " + suffix,
                    LocalDate.of(2026, 1, 1),
                    LocalDate.of(2026, 12, 31)
                )
            );

        periodId = period.id();

        criterionDelivery = performance.addCriterion(
            periodId,
            new PerformanceService.CriterionRequest(
                "DELIVERY",
                "Delivery",
                "Timeliness and delivery context",
                new BigDecimal("60.00"),
                1
            )
        ).id();

        assertThrows(
            RuntimeException.class,
            () -> performance.openPeriod(periodId)
        );

        criterionQuality = performance.addCriterion(
            periodId,
            new PerformanceService.CriterionRequest(
                "QUALITY",
                "Quality",
                "Quality and impact",
                new BigDecimal("40.00"),
                2
            )
        ).id();

        performance.openPeriod(periodId);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    // =========================================================
    // EXISTING PERFORMANCE TESTS
    // =========================================================

    
        @Test
void lifecycleCalculatesEvidenceBasedScoreAndProtectsSubmittedHistory() {

    // Authenticate as Department Head.
    authenticate(
        managerAccount,
        "DEPARTMENT_HEAD",
        departmentPermissions(),
        department
    );

    CurrentPrincipal principal = (CurrentPrincipal) SecurityContextHolder
        .getContext()
        .getAuthentication()
        .getPrincipal();

    // Verify the test principal.
    assertNotNull(department.id, "Department ID must not be null");
    assertNotNull(principal.employeeId(), "Principal employee ID is null");

    assertTrue(
        principal.roleCodes().contains("DEPARTMENT_HEAD"),
        "Department Head role is missing: " + principal.roleCodes()
    );

    assertTrue(
        principal.permissionCodes().contains("PERFORMANCE_EVALUATE"),
        "Performance evaluation permission is missing: "
            + principal.permissionCodes()
    );

    assertTrue(
        principal.departmentIds().contains(department.id),
        "Department scope is missing. Expected: "
            + department.id
            + ", actual: "
            + principal.departmentIds()
    );

    // Create review.
    var review = performance.createReview(
        new PerformanceService.CreateReviewRequest(
            periodId,
            employee.id,
            department.id
        )
    );

    // Verify the created review belongs to the expected department.
    assertNotNull(review.id(), "Review ID must not be null");

    assertEquals(
        department.id,
        review.departmentId(),
        "Created review has an unexpected department"
    );

    assertNotEquals(
        principal.employeeId(),
        employee.id,
        "Manager must not be the employee being reviewed"
    );

    PerformanceReview persistedReview = reviews.findDetailedById(review.id())
        .orElseThrow();
    assertEquals(
        department.id,
        persistedReview.department.id,
        "Persisted review must retain its owning department"
    );
    assertDoesNotThrow(() -> performanceAccess.assertCanEvaluate(persistedReview));

    TransactionTemplate diagnosticTransaction =
        new TransactionTemplate(transactionManager);
    diagnosticTransaction.executeWithoutResult(status -> {
        reviewPeriods.findByIdForUpdate(periodId).orElseThrow();
        PerformanceReview lockedReview = reviews.findByIdForUpdate(review.id())
            .orElseThrow();
        assertNotNull(lockedReview.department);
        assertEquals(department.id, lockedReview.department.id);
        performanceAccess.assertCanEvaluate(lockedReview);
    });

    // Add objective.
    var objective = performance.addObjective(
        review.id(),
        new PerformanceService.ObjectiveRequest(
            "Reduce processing time",
            "Improve documented processing flow",
            "minutes",
            new BigDecimal("100"),
            new BigDecimal("25"),
            "minutes"
        )
    );

    assertEquals(
        new BigDecimal("25.00"),
        objective.progressPercent()
    );

    // Create blocked task as supporting evidence.
    Task blocked = new Task();
    blocked.code = "T-PERF-" + suffix;
    blocked.name = "Dependency task";
    blocked.ownerDepartment = department;
    blocked.status = TaskStatus.BLOCKED;
    blocked.priority = TaskPriority.URGENT;
    blocked.active = true;
    blocked.createdBy = managerEmployee;

    blocked = tasks.saveAndFlush(blocked);

    jdbc.update(
        "INSERT INTO task_assignees "
            + "(task_id, employee_id, assigned_by_employee_id, assigned_at) "
            + "VALUES (?,?,?,NOW())",
        blocked.id,
        employee.id,
        managerEmployee.id
    );

    // Employee submits evidence and self-assessment.
    authenticate(
        employeeAccount,
        "EMPLOYEE",
        Set.of("PERFORMANCE_VIEW", "PERFORMANCE_SELF_ASSESS")
    );

    performance.addEvidence(
        review.id(),
        new PerformanceService.EvidenceRequest(
            PerformanceEvidenceType.TASK,
            blocked.id,
            null,
            null,
            "Delivered work while resolving a dependency",
            "High complexity dependency",
            "Owned technical investigation",
            "Task is blocked pending external approval",
            "Escalated with documented alternatives"
        )
    );

    var self = performance.submitSelfAssessment(
        review.id(),
        evaluation(
            "Self reflection",
            criterionDelivery,
            4,
            criterionQuality,
            3
        )
    );

    assertEquals(new BigDecimal("3.60"), self.overallScore());

    assertEquals(
        new BigDecimal("2.4000"),
        self.scores().getFirst().weightedContribution()
    );

    assertEquals(
        1,
        performance.getReview(review.id()).evidence().size()
    );

    assertEquals(
        blocked.id,
        performance.getReview(review.id())
            .evidence()
            .getFirst()
            .taskId()
    );

    assertEquals(
        new BigDecimal("3.60"),
        performance.getReview(review.id())
            .evaluations()
            .getFirst()
            .overallScore()
    );

    // Department Head submits manager evaluation.
    authenticate(
        managerAccount,
        "DEPARTMENT_HEAD",
        departmentPermissions(),
        department
    );

    var manager = performance.evaluate(
        review.id(),
        evaluation(
            "Manager review",
            criterionDelivery,
            5,
            criterionQuality,
            4
        )
    );

    assertEquals(new BigDecimal("4.60"), manager.overallScore());

    // Submitted review content must be protected from modification.
    assertThrows(
        RuntimeException.class,
        () -> performance.updateObjective(
            review.id(),
            objective.id(),
            new PerformanceService.ObjectiveRequest(
                "Changed",
                null,
                "minutes",
                new BigDecimal("100"),
                new BigDecimal("90"),
                "minutes"
            )
        )
    );

    // General Manager approves the review.
    authenticate(
        managerAccount,
        "GENERAL_MANAGER",
        globalPermissions()
    );

    assertEquals(
        PerformanceReviewStatus.APPROVED,
        performance.approve(review.id()).status()
    );

    // Verify review history.
    assertEquals(
        List.of(
            PerformanceReviewStatus.DRAFT,
            PerformanceReviewStatus.SELF_SUBMITTED,
            PerformanceReviewStatus.EVALUATED,
            PerformanceReviewStatus.APPROVED
        ),
        performance.reviewHistory(review.id())
            .stream()
            .map(PerformanceService.HistoryView::toStatus)
            .toList()
    );

    // Verify exactly one self-assessment.
    assertEquals(
        1,
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM performance_evaluations "
                + "WHERE review_id=? AND evaluation_type='SELF'",
            Integer.class,
            review.id()
        )
    );

    // Verify exactly one manager evaluation.
    assertEquals(
        1,
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM performance_evaluations "
                + "WHERE review_id=? AND evaluation_type='MANAGER'",
            Integer.class,
            review.id()
        )
    );

    // Verify audit events.
    for (String event : List.of(
        "PERFORMANCE_REVIEW_CREATED",
        "PERFORMANCE_SELF_ASSESSMENT_SUBMITTED",
        "PERFORMANCE_EVALUATION_SUBMITTED",
        "PERFORMANCE_REVIEW_APPROVED"
    )) {
        assertTrue(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM security_audit_events "
                    + "WHERE event_type=? AND details LIKE ?",
                Integer.class,
                event,
                "%reviewId=" + review.id() + "%"
            ) > 0,
            event
        );
    }
}

    @Test
    void employeesAndDepartmentHeadsAreRestrictedToOwnRecordsAndScopes() {

        authenticate(
            managerAccount,
            "GENERAL_MANAGER",
            globalPermissions()
        );

        var review = performance.createReview(
            new PerformanceService.CreateReviewRequest(
                periodId,
                employee.id,
                department.id
            )
        );

        var otherReview = performance.createReview(
            new PerformanceService.CreateReviewRequest(
                periodId,
                outsiderEmployee.id,
                otherDepartment.id
            )
        );

        authenticate(
            employeeAccount,
            "EMPLOYEE",
            Set.of("PERFORMANCE_VIEW", "PERFORMANCE_SELF_ASSESS")
        );

        assertEquals(
            review.id(),
            performance.getReview(review.id()).id()
        );

        assertThrows(
            AccessDeniedException.class,
            () -> performance.getReview(otherReview.id())
        );

        assertEquals(
            1,
            performance.listReviews(null, null, null, null, 0, 20)
                .getTotalElements()
        );

        assertThrows(
            AccessDeniedException.class,
            () -> performance.evaluate(
                review.id(),
                evaluation(
                    "unauthorized",
                    criterionDelivery,
                    3,
                    criterionQuality,
                    3
                )
            )
        );

        authenticate(
            outsiderAccount,
            "DEPARTMENT_HEAD",
            departmentPermissions(),
            otherDepartment
        );

        assertEquals(
            otherReview.id(),
            performance.getReview(otherReview.id()).id()
        );

        assertThrows(
            AccessDeniedException.class,
            () -> performance.getReview(review.id())
        );

        assertEquals(
            1,
            performance.listReviews(null, null, null, null, 0, 20)
                .getTotalElements()
        );
    }

    @Test
    void failedReviewInsertRollsBackWithoutHistoryOrAudit() {

        UserAccount invalid = new UserAccount();
        invalid.id = Long.MAX_VALUE;
        invalid.employee = managerEmployee;
        invalid.email = "missing@example.org";
        invalid.passwordHash = "unused";
        invalid.accountStatus = AccountStatus.ACTIVE;

        authenticate(
            invalid,
            "GENERAL_MANAGER",
            globalPermissions()
        );

        assertThrows(
            RuntimeException.class,
            () -> performance.createReview(
                new PerformanceService.CreateReviewRequest(
                    periodId,
                    employee.id,
                    department.id
                )
            )
        );

        assertEquals(
            0,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM performance_reviews " +
                "WHERE period_id=? AND employee_id=?",
                Integer.class,
                periodId,
                employee.id
            )
        );

        assertEquals(
            0,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM security_audit_events " +
                "WHERE event_type='PERFORMANCE_REVIEW_CREATED' " +
                "AND details LIKE ?",
                Integer.class,
                "%employeeId=" + employee.id + "%"
            )
        );
    }

    @Test
    void documentEvidenceUsesExistingDocumentAuthorization() {

        authenticate(
            managerAccount,
            "GENERAL_MANAGER",
            globalPermissions()
        );

        var review = performance.createReview(
            new PerformanceService.CreateReviewRequest(
                periodId,
                employee.id,
                department.id
            )
        );

        Document document = new Document();
        document.title = "Contribution evidence";
        document.uploadedBy = managerAccount;
        document.owner = managerEmployee;

        document = documents.saveAndFlush(document);

        var recorded = performance.addEvidence(
            review.id(),
            new PerformanceService.EvidenceRequest(
                PerformanceEvidenceType.DOCUMENT,
                null,
                null,
                document.id,
                "Reviewed design and delivery evidence",
                null,
                "Cross-team responsibility",
                "Documented impact",
                "Completed before deadline"
            )
        );

        assertEquals(
            PerformanceEvidenceType.DOCUMENT,
            recorded.type()
        );

        assertEquals(document.id, recorded.documentId());

        assertEquals(
            document.id,
            performance.getReview(review.id())
                .evidence()
                .getFirst()
                .documentId()
        );
    }

    @Test
    void failedScoreInsertRollsBackEvaluationReviewStatusHistoryAndAudit() {

        authenticate(
            managerAccount,
            "GENERAL_MANAGER",
            globalPermissions()
        );

        var review = performance.createReview(
            new PerformanceService.CreateReviewRequest(
                periodId,
                employee.id,
                department.id
            )
        );

        jdbc.execute(
            "ALTER TABLE performance_evaluation_scores " +
            "ADD CONSTRAINT ck_test_fail_performance_score " +
            "CHECK (criterion_id <> " + criterionDelivery +
            " OR score <> 4)"
        );

        try {

            authenticate(
                employeeAccount,
                "EMPLOYEE",
                Set.of("PERFORMANCE_VIEW", "PERFORMANCE_SELF_ASSESS")
            );

            assertThrows(
                RuntimeException.class,
                () -> performance.submitSelfAssessment(
                    review.id(),
                    evaluation(
                        "rollback",
                        criterionDelivery,
                        4,
                        criterionQuality,
                        3
                    )
                )
            );

        } finally {

            jdbc.execute(
                "ALTER TABLE performance_evaluation_scores " +
                "DROP CHECK ck_test_fail_performance_score"
            );
        }

        assertEquals(
            "DRAFT",
            jdbc.queryForObject(
                "SELECT status FROM performance_reviews WHERE id=?",
                String.class,
                review.id()
            )
        );

        assertEquals(
            0,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM performance_evaluations " +
                "WHERE review_id=?",
                Integer.class,
                review.id()
            )
        );

        assertEquals(
            1,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM performance_review_history " +
                "WHERE review_id=?",
                Integer.class,
                review.id()
            )
        );

        assertEquals(
            0,
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM security_audit_events " +
                "WHERE event_type='PERFORMANCE_SELF_ASSESSMENT_SUBMITTED' " +
                "AND details LIKE ?",
                Integer.class,
                "%reviewId=" + review.id() + "%"
            )
        );
    }

    // =========================================================
    // CONCURRENCY TEST
    // =========================================================

    @Test
    void concurrentSelfAssessmentSubmissionAllowsOnlyOneSuccessfulSubmission()
        throws Exception {

        authenticate(
            managerAccount,
            "GENERAL_MANAGER",
            globalPermissions()
        );

        var review = performance.createReview(
            new PerformanceService.CreateReviewRequest(
                periodId,
                employee.id,
                department.id
            )
        );

        TransactionTemplate transactionTemplate =
            new TransactionTemplate(transactionManager);

        int numberOfWorkers = 2;

        ExecutorService executor =
            Executors.newFixedThreadPool(numberOfWorkers);

        CountDownLatch ready = new CountDownLatch(numberOfWorkers);
        CountDownLatch start = new CountDownLatch(1);

        try {

            List<Future<Boolean>> futures = new ArrayList<>();

            for (int i = 0; i < numberOfWorkers; i++) {

                final int workerNumber = i;

                Future<Boolean> future = executor.submit(() -> {

                    SecurityContextHolder.clearContext();

                    try {

                        authenticate(
                            employeeAccount,
                            "EMPLOYEE",
                            Set.of(
                                "PERFORMANCE_VIEW",
                                "PERFORMANCE_SELF_ASSESS"
                            )
                        );

                        ready.countDown();

                        if (!start.await(10, TimeUnit.SECONDS)) {
                            throw new IllegalStateException(
                                "Concurrent test start timed out"
                            );
                        }

                        return transactionTemplate.execute(status -> {

                            performance.submitSelfAssessment(
                                review.id(),
                                evaluation(
                                    "Concurrent self-assessment "
                                        + workerNumber,
                                    criterionDelivery,
                                    4,
                                    criterionQuality,
                                    3
                                )
                            );

                            return true;
                        });

                    } catch (InvalidOperation expected) {

                        return false;

                    } finally {

                        SecurityContextHolder.clearContext();
                    }
                });

                futures.add(future);
            }

            assertTrue(
                ready.await(10, TimeUnit.SECONDS),
                "Workers did not become ready"
            );

            start.countDown();

            int successfulSubmissions = 0;
            int rejectedSubmissions = 0;

            for (Future<Boolean> future : futures) {

                Boolean succeeded = future.get(30, TimeUnit.SECONDS);

                if (Boolean.TRUE.equals(succeeded)) {
                    successfulSubmissions++;
                } else {
                    rejectedSubmissions++;
                }
            }

            assertEquals(
                1,
                successfulSubmissions,
                "Exactly one concurrent submission should succeed"
            );

            assertEquals(
                1,
                rejectedSubmissions,
                "The other submission should be rejected"
            );

            assertEquals(
                "SELF_SUBMITTED",
                jdbc.queryForObject(
                    "SELECT status FROM performance_reviews WHERE id=?",
                    String.class,
                    review.id()
                )
            );

            assertEquals(
                1,
                jdbc.queryForObject(
                    "SELECT COUNT(*) FROM performance_evaluations " +
                    "WHERE review_id=? AND evaluation_type='SELF'",
                    Integer.class,
                    review.id()
                ),
                "Only one self-assessment evaluation should be stored"
            );

            assertEquals(
                2,
                jdbc.queryForObject(
                    "SELECT COUNT(*) FROM performance_review_history " +
                    "WHERE review_id=?",
                    Integer.class,
                    review.id()
                ),
                "Expected initial DRAFT history and one submission transition"
            );

            assertEquals(
                1,
                jdbc.queryForObject(
                    "SELECT COUNT(*) FROM security_audit_events " +
                    "WHERE event_type='PERFORMANCE_SELF_ASSESSMENT_SUBMITTED' " +
                    "AND details LIKE ?",
                    Integer.class,
                    "%reviewId=" + review.id() + "%"
                ),
                "Only one self-assessment submission audit event should exist"
            );

        } finally {

            start.countDown();

            executor.shutdownNow();

            assertTrue(
                executor.awaitTermination(10, TimeUnit.SECONDS),
                "Concurrency test executor did not terminate"
            );

            SecurityContextHolder.clearContext();
        }
    }

    // =========================================================
    // TEST HELPERS
    // =========================================================

    private PerformanceService.EvaluationRequest evaluation(
        String summary,
        Long first,
        int firstScore,
        Long second,
        int secondScore
    ) {

        return new PerformanceService.EvaluationRequest(
            summary,
            "strengths",
            "improvements",
            "recommendations",
            List.of(
                new PerformanceService.CriterionScoreRequest(
                    first,
                    firstScore,
                    "evidence"
                ),
                new PerformanceService.CriterionScoreRequest(
                    second,
                    secondScore,
                    "context"
                )
            )
        );
    }

    private Set<String> globalPermissions() {

        return Set.of(
            "PERFORMANCE_VIEW",
            "PERFORMANCE_MANAGE",
            "PERFORMANCE_EVALUATE",
            "PERFORMANCE_APPROVE",
            "PERFORMANCE_SELF_ASSESS",
            "EMPLOYEE_VIEW"
        );
    }

    private Set<String> departmentPermissions() {

        return Set.of(
            "PERFORMANCE_VIEW",
            "PERFORMANCE_EVALUATE",
            "EMPLOYEE_VIEW"
        );
    }

    private void authenticate(
        UserAccount account,
        String roleCode,
        Set<String> codes
    ) {
        authenticate(account, roleCode, codes, null);
    }

    private void authenticate(
        UserAccount account,
        String roleCode,
        Set<String> codes,
        Department scope
    ) {

        SystemRole role = new SystemRole();
        role.code = roleCode;

        role.rolePermissions = codes.stream()
            .map(code -> {

                Permission permission = new Permission();
                permission.code = code;

                RolePermission rolePermission = new RolePermission();
                rolePermission.permission = permission;

                return rolePermission;

            })
            .toList();

        EmployeeRoleAssignment assignment =
            new EmployeeRoleAssignment();

        assignment.role = role;
        assignment.department = scope;

        CurrentPrincipal principal = new CurrentPrincipal(
            account,
            List.of(assignment),
            scope == null ? Set.of() : Set.of(scope.id)
        );

        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(
                principal,
                null,
                principal.getAuthorities()
            )
        );
    }

    private Department department(
        Organization org,
        String code
    ) {

        Department d = new Department();
        d.organization = org;
        d.name = code;
        d.code = code;

        return departments.saveAndFlush(d);
    }

    private Employee employee(
        String number,
        String email
    ) {

        Employee e = new Employee();
        e.employeeNumber = number;
        e.firstName = "Test";
        e.lastName = number;
        e.email = email;
        e.employmentStatus = EmploymentStatus.ACTIVE;
        e.dateJoined = LocalDate.of(2020, 1, 1);

        return employees.saveAndFlush(e);
    }

    private void membership(
        Employee e,
        Department d
    ) {

        EmployeeDepartmentMembership m =
            new EmployeeDepartmentMembership();

        m.employee = e;
        m.department = d;
        m.startDate = LocalDate.of(2020, 1, 1);

        memberships.saveAndFlush(m);
    }

    private UserAccount account(Employee e) {

        UserAccount a = new UserAccount();
        a.employee = e;
        a.email = e.email;
        a.passwordHash = "test";
        a.accountStatus = AccountStatus.ACTIVE;

        return accounts.saveAndFlush(a);
    }
}
