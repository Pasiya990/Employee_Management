package com.slecic.slecic_management.security.audit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import tools.jackson.databind.ObjectMapper;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.*;
import com.slecic.slecic_management.security.role.*;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class SecurityAuditPersistenceIntegrationTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("slecic_audit_it")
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

    @Autowired SecurityAuditService audit;
    @Autowired SecurityAuditRepository auditEvents;
    @Autowired EmployeeRepository employees;
    @Autowired UserAccountRepository accounts;
    @Autowired EmployeeRoleAssignmentRepository assignments;
    @Autowired SystemRoleRepository roles;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;

    private String suffix;
    private String password;
    private UserAccount chairman;
    private UserAccount generalManager;
    private UserAccount employee;
    private UserAccount subject;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 8).toLowerCase(Locale.ROOT);
        password = "Audit-Test-Password-42!";
        chairman = createAccount("chairman", "CHAIRMAN");
        generalManager = createAccount("general-manager", "GENERAL_MANAGER");
        employee = createAccount("employee", "EMPLOYEE");
        subject = createAccount("subject", "EMPLOYEE");
    }

    @Test
    void persistsActorSubjectEventAndResourceReferences() {
        audit.record(
            "AUDIT_TEST_EVENT", chairman.id, subject.id, subject.employee.id,
            "PROJECT", 812L, "non-sensitive audit context"
        );

        SecurityAuditEvent event = auditEvents.findAll().stream()
            .filter(row -> "AUDIT_TEST_EVENT".equals(row.eventType))
            .findFirst().orElseThrow();
        assertEquals(chairman.id, event.actor.getId());
        assertEquals(subject.id, event.subjectAccount.getId());
        assertEquals(subject.employee.id, event.subjectEmployee.getId());
        assertEquals("PROJECT", event.resourceType);
        assertEquals(812L, event.resourceId);
        assertEquals("non-sensitive audit context", event.details);
        assertNotNull(event.occurredAt);
    }

    @Test
    void filtersAndPaginationUsePersistedAuditEvents() {
        audit.record("FILTER_EVENT", chairman.id, subject.id, subject.employee.id,
            "PROJECT", 901L, "first");
        audit.record("FILTER_EVENT", chairman.id, subject.id, subject.employee.id,
            "PROJECT", 902L, "second");
        audit.record("OTHER_EVENT", employee.id, subject.id, subject.employee.id,
            "TASK", 901L, "third");

        var filtered = audit.search(
            "FILTER_EVENT", chairman.id, subject.id, subject.employee.id,
            "PROJECT", null, null, null,
            org.springframework.data.domain.PageRequest.of(0, 1)
        );

        assertEquals(2, filtered.getTotalElements());
        assertEquals(1, filtered.getContent().size());
        assertEquals("FILTER_EVENT", filtered.getContent().getFirst().eventType);

        var resourceFiltered = audit.search(
            "FILTER_EVENT", null, null, null, "PROJECT", 902L,
            null, null, org.springframework.data.domain.PageRequest.of(0, 10)
        );
        assertEquals(1, resourceFiltered.getTotalElements());
        assertEquals(902L, resourceFiltered.getContent().getFirst().resourceId);
    }

    @Test
    void auditEndpointRequiresChairmanAuditPermissionAndLimitsReturnedFields() throws Exception {
        audit.record("VISIBLE_EVENT", chairman.id, subject.id, subject.employee.id,
            "PROJECT", 77L, "safe audit detail");

        mvc.perform(get("/api/v1/security/audit-events"))
            .andExpect(status().isUnauthorized());

        MockHttpSession employeeSession = login(employee);
        mvc.perform(get("/api/v1/security/audit-events")
                .session(employeeSession))
            .andExpect(status().isForbidden());

        MockHttpSession generalManagerSession = login(generalManager);
        mvc.perform(get("/api/v1/security/audit-events")
                .session(generalManagerSession))
            .andExpect(status().isForbidden());

        MockHttpSession chairmanSession = login(chairman);
        mvc.perform(get("/api/v1/security/audit-events")
                .session(chairmanSession)
                .param("eventType", "VISIBLE_EVENT")
                .param("resourceType", "PROJECT")
                .param("resourceId", "77")
                .param("size", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].actorAccountId").value(chairman.id))
            .andExpect(jsonPath("$.content[0].resourceType").value("PROJECT"))
            .andExpect(jsonPath("$.content[0].resourceId").value(77))
            .andExpect(jsonPath("$.content[0].details").value("safe audit detail"))
            .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist())
            .andExpect(jsonPath("$.content[0].email").doesNotExist());
    }

    @Test
    void serviceTruncatesLongDetailsAndRejectsInvalidResourcePairs() {
        String longDetails = "x".repeat(600);
        audit.record("LONG_DETAILS", chairman.id, null, null, longDetails);
        SecurityAuditEvent stored = auditEvents.findAll().stream()
            .filter(row -> "LONG_DETAILS".equals(row.eventType))
            .findFirst().orElseThrow();
        assertEquals(500, stored.details.length());

        assertThrows(IllegalArgumentException.class, () -> audit.record(
            "BAD_RESOURCE", chairman.id, null, null, "PROJECT", null, "safe"
        ));
    }

    private UserAccount createAccount(String label, String roleCode) {
        Employee e = new Employee();
        e.employeeNumber = "A-" + label + "-" + suffix;
        e.firstName = label;
        e.lastName = "Audit";
        e.email = label + "-" + suffix + "@example.org";
        e.employmentStatus = EmploymentStatus.ACTIVE;
        e.dateJoined = LocalDate.of(2020, 1, 1);
        e = employees.saveAndFlush(e);

        UserAccount a = new UserAccount();
        a.employee = e;
        a.email = e.email;
        a.passwordHash = passwordEncoder.encode(password);
        a.accountStatus = AccountStatus.ACTIVE;
        a = accounts.saveAndFlush(a);

        EmployeeRoleAssignment assignment = new EmployeeRoleAssignment();
        assignment.employee = e;
        assignment.role = roles.findByCode(roleCode).orElseThrow();
        assignment.startDate = LocalDate.now().minusDays(1);
        assignments.saveAndFlush(assignment);
        return a;
    }

    private MockHttpSession login(UserAccount account) throws Exception {
        Csrf csrf = csrf();
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(
                    Map.of("email", account.email, "password", password)
                )))
            .andExpect(status().isOk())
            .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private Csrf csrf() throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/auth/csrf"))
            .andExpect(status().isOk())
            .andReturn();
        String token = objectMapper.readTree(result.getResponse().getContentAsString())
            .get("token").asText();
        return new Csrf(result.getResponse().getCookie("XSRF-TOKEN"), token);
    }

    private record Csrf(jakarta.servlet.http.Cookie cookie, String token) {}
}
