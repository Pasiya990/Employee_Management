package com.slecic.slecic_management.notification;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import tools.jackson.databind.ObjectMapper;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.*;
import com.slecic.slecic_management.security.role.*;
import java.time.LocalDate;
import java.util.Locale;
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
class NotificationPersistenceIntegrationTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("slecic_notifications_it")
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

    @Autowired NotificationService notifications;
    @Autowired UserNotificationRepository notificationRepository;
    @Autowired EmployeeRepository employees;
    @Autowired UserAccountRepository accounts;
    @Autowired EmployeeRoleAssignmentRepository assignments;
    @Autowired SystemRoleRepository roles;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;

    private UserAccount firstUser;
    private UserAccount secondUser;
    private String password;
    private String suffix;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 8).toLowerCase(Locale.ROOT);
        password = "Notification-Test-Password-42!";
        firstUser = createEmployeeAccount("first");
        secondUser = createEmployeeAccount("second");
    }

    @Test
    void persistsNotificationAndRecipientRelationship() {
        var view = create(firstUser, "Project update", "A project changed", "PROJECT", 23L);

        UserNotification stored = notificationRepository.findById(view.id).orElseThrow();

        assertEquals(firstUser.id, stored.recipient.getId());
        assertEquals("PROJECT", stored.resourceType);
        assertEquals(23L, stored.resourceId);
        assertNotNull(stored.createdAt);
        assertNull(stored.readAt);
    }

    @Test
    void readTimestampUnreadCountAndPaginationUsePersistedRows() {
        var one = create(firstUser, "one", "first", null, null);
        create(firstUser, "two", "second", null, null);
        create(firstUser, "three", "third", null, null);
        create(secondUser, "private", "another recipient", null, null);

        assertEquals(3, notifications.unreadCount(firstUser.id));
        var firstPage = notifications.list(firstUser.id, org.springframework.data.domain.PageRequest.of(0, 2));
        var secondPage = notifications.list(firstUser.id, org.springframework.data.domain.PageRequest.of(1, 2));
        assertEquals(3, firstPage.getTotalElements());
        assertEquals(2, firstPage.getContent().size());
        assertEquals(1, secondPage.getContent().size());
        assertTrue(firstPage.getContent().stream().noneMatch(n -> n.title().equals("private")));

        notifications.markAsRead(firstUser.id, one.id);
        UserNotification marked = notificationRepository.findById(one.id).orElseThrow();
        assertNotNull(marked.readAt);
        assertEquals(2, notifications.unreadCount(firstUser.id));
        assertEquals(1, notifications.unreadCount(secondUser.id));
    }

    @Test
    void markAllReadChangesOnlyTheRequestedRecipient() {
        var first = create(firstUser, "one", "first", null, null);
        create(firstUser, "two", "second", null, null);
        var other = create(secondUser, "other", "private", null, null);

        assertEquals(2, notifications.markAllAsRead(firstUser.id));

        assertNotNull(notificationRepository.findById(first.id).orElseThrow().readAt);
        assertEquals(0, notifications.unreadCount(firstUser.id));
        assertNull(notificationRepository.findById(other.id).orElseThrow().readAt);
        assertEquals(1, notifications.unreadCount(secondUser.id));
    }

    @Test
    void recipientForeignKeyRejectsUnknownAccount() {
        assertThrows(RuntimeException.class, () -> notifications.create(
            Long.MAX_VALUE, "TEST", "title", "message", null, null
        ));
        assertEquals(0, notifications.unreadCount(Long.MAX_VALUE));
    }

    @Test
    void routesRequireAuthenticationPreserveSessionAndEnforceRecipientAndCsrf() throws Exception {
        var own = create(firstUser, "own", "first user's notification", null, null);
        var other = create(secondUser, "other", "second user's notification", null, null);

        mvc.perform(get("/api/v1/notifications"))
            .andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/v1/notifications/" + own.id + "/read"))
            .andExpect(status().isForbidden());

        MockHttpSession session = login(firstUser);
        mvc.perform(get("/api/v1/notifications")
                .session(session)
                .param("recipientId", secondUser.id.toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].title").value("own"));

        mvc.perform(patch("/api/v1/notifications/" + own.id + "/read")
                .session(session))
            .andExpect(status().isForbidden());

        Csrf csrf = csrf();

        // The identifier is valid but belongs to another recipient.
        mvc.perform(patch("/api/v1/notifications/" + other.id + "/read")
                .session(session)
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token())
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNotFound());

        csrf = csrf();
        mvc.perform(patch("/api/v1/notifications/" + own.id + "/read")
                .session(session)
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token()))
            .andExpect(status().isOk());

        assertNull(notificationRepository.findById(other.id).orElseThrow().readAt);
        assertNotNull(notificationRepository.findById(own.id).orElseThrow().readAt);
    }

    private UserNotification create(
        UserAccount recipient, String title, String message,
        String resourceType, Long resourceId
    ) {
        return notifications.create(
            recipient.id, "TEST_NOTIFICATION", title, message,
            resourceType, resourceId
        );
    }

    private UserAccount createEmployeeAccount(String label) {
        Employee employee = new Employee();
        employee.employeeNumber = "N-" + label + "-" + suffix;
        employee.firstName = label;
        employee.lastName = "Notification";
        employee.email = label + "-" + suffix + "@example.org";
        employee.employmentStatus = EmploymentStatus.ACTIVE;
        employee.dateJoined = LocalDate.of(2020, 1, 1);
        employee = employees.saveAndFlush(employee);

        UserAccount account = new UserAccount();
        account.employee = employee;
        account.email = employee.email;
        account.passwordHash = passwordEncoder.encode(password);
        account.accountStatus = AccountStatus.ACTIVE;
        account = accounts.saveAndFlush(account);

        EmployeeRoleAssignment assignment = new EmployeeRoleAssignment();
        assignment.employee = employee;
        assignment.role = roles.findByCode("EMPLOYEE").orElseThrow();
        assignment.startDate = LocalDate.now().minusDays(1);
        assignments.saveAndFlush(assignment);
        return account;
    }

    private MockHttpSession login(UserAccount account) throws Exception {
        Csrf csrf = csrf();
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(
                    java.util.Map.of("email", account.email, "password", password)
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
