package com.slecic.slecic_management.document;

import static org.junit.jupiter.api.Assertions.*;

import com.slecic.slecic_management.department.*;
import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.organization.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.EmployeeRoleAssignment;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.permission.Permission;
import com.slecic.slecic_management.security.role.RolePermission;
import com.slecic.slecic_management.security.role.SystemRole;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@Testcontainers(disabledWithoutDocker = true)
class DocumentPersistenceIntegrationTest {
    @Container static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("slecic_documents_it").withUsername("test").withPassword("test");
    static final java.nio.file.Path STORAGE = PathHolder.root();

    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("app.documents.storage-root", STORAGE::toString);
    }

    @Autowired DocumentService documents;
    @Autowired DocumentRepository documentRepository;
    @Autowired DocumentVersionRepository versions;
    @Autowired EmployeeRepository employees;
    @Autowired UserAccountRepository accounts;
    @Autowired OrganizationRepository organizations;
    @Autowired DepartmentRepository departments;
    @Autowired JdbcTemplate jdbc;

    private String suffix;
    private UserAccount actor;
    private Employee employee;
    private Department department;

    @BeforeEach void setup() {
        suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        Organization organization = new Organization(); organization.name = "Docs " + suffix; organization.code = "D-" + suffix;
        organization = organizations.saveAndFlush(organization);
        department = new Department(); department.organization = organization; department.name = "Docs Dept"; department.code = "DD-" + suffix;
        department = departments.saveAndFlush(department);
        employee = employee("DOC-" + suffix, "doc-" + suffix.toLowerCase(Locale.ROOT) + "@example.org");
        actor = account(employee); authenticate(actor, "GENERAL_MANAGER", Set.of("DOCUMENT_VIEW", "DOCUMENT_DOWNLOAD", "DOCUMENT_UPLOAD", "DOCUMENT_UPDATE", "DOCUMENT_SHARE", "DOCUMENT_DELETE"));
    }

    @AfterEach void cleanup() { SecurityContextHolder.clearContext(); }

    @AfterAll static void removeStorage() throws Exception {
        if (Files.exists(STORAGE)) try (var paths = Files.walk(STORAGE)) { paths.sorted(Comparator.reverseOrder()).forEach(p -> { try { Files.deleteIfExists(p); } catch (Exception ignored) {} }); }
    }

    @Test void uploadPersistsMetadataFileAndAudit() throws Exception {
        DocumentService.View view = upload("alpha", "alpha.txt", "first document");
        Document stored = documentRepository.findById(view.id()).orElseThrow();
        assertEquals(actor.id, stored.uploadedBy.getId());
        assertEquals(1, stored.currentVersion);
        assertEquals("first document", new String(documents.download(view.id(), null).content(), StandardCharsets.UTF_8));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM security_audit_events WHERE event_type='DOCUMENT_UPLOADED' AND details LIKE ?", Integer.class, "%documentId=" + view.id() + "%"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM security_audit_events WHERE event_type='DOCUMENT_DOWNLOADED' AND details LIKE ?", Integer.class, "%documentId=" + view.id() + "%"));
    }

    @Test void versionsAreImmutableAndPreviousFileRemainsDownloadable() {
        DocumentService.View view = upload("versioned", "v1.txt", "version one");
        documents.uploadVersion(view.id(), file("v2.txt", "version two"));
        assertEquals(2, documentRepository.findById(view.id()).orElseThrow().currentVersion);
        assertEquals(List.of(2, 1), documents.history(view.id()).stream().map(DocumentService.VersionView::version).toList());
        assertEquals("version one", new String(documents.download(view.id(), 1).content(), StandardCharsets.UTF_8));
        assertEquals("version two", new String(documents.download(view.id(), null).content(), StandardCharsets.UTF_8));
        assertEquals(2, versions.findByDocumentIdOrderByVersionNumberDesc(view.id()).size());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM security_audit_events WHERE event_type='DOCUMENT_VERSION_UPLOADED' AND details LIKE ?", Integer.class, "%documentId=" + view.id() + "%"));
    }

    @Test void searchAndPaginationApplyAfterAuthorizationAndPersistedFiltering() {
        upload("matching one", "one.txt", "one"); upload("matching two", "two.txt", "two"); upload("other", "other.txt", "other");
        var firstPage = documents.list("matching", null, null, null, 0, 1);
        assertEquals(2, firstPage.getTotalElements()); assertEquals(1, firstPage.getContent().size());
        assertEquals(1, documents.list("matching", null, null, null, 1, 1).getContent().size());
        assertEquals(0, documents.list("missing", null, null, null, 0, 20).getTotalElements());
    }

    @Test void explicitShareGrantsAndRevocationRemovesAccess() {
        DocumentService.View view = upload("shared", "share.txt", "shared content");
        Employee recipient = employee("REC-" + suffix, "recipient-" + suffix.toLowerCase(Locale.ROOT) + "@example.org");
        UserAccount recipientAccount = account(recipient);
        documents.share(view.id(), new DocumentService.ShareRequest(recipient.id, DocumentPermission.READ));
        authenticate(recipientAccount, "EMPLOYEE", Set.of());
        assertEquals(view.id(), documents.get(view.id()).id());
        assertEquals("shared content", new String(documents.download(view.id(), null).content(), StandardCharsets.UTF_8));
        authenticate(actor, "GENERAL_MANAGER", Set.of("DOCUMENT_VIEW", "DOCUMENT_DOWNLOAD", "DOCUMENT_UPLOAD", "DOCUMENT_UPDATE", "DOCUMENT_SHARE", "DOCUMENT_DELETE"));
        documents.revokeShare(view.id(), recipient.id, DocumentPermission.READ);
        authenticate(recipientAccount, "EMPLOYEE", Set.of());
        assertThrows(AccessDeniedException.class, () -> documents.get(view.id()));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM security_audit_events WHERE event_type='DOCUMENT_SHARED' AND details LIKE ?", Integer.class, "%documentId=" + view.id() + "%"));
    }

    @Test void roleAndDepartmentLinksDoNotGrantAutomaticOrganizationAccess() {
        DocumentService.View view = upload("scoped", "scope.txt", "scoped data");
        Employee coworker = employee("COW-" + suffix, "coworker-" + suffix.toLowerCase(Locale.ROOT) + "@example.org");
        UserAccount coworkerAccount = account(coworker);
        authenticate(coworkerAccount, "EMPLOYEE", Set.of("DOCUMENT_VIEW", "DOCUMENT_DOWNLOAD"));
        assertThrows(AccessDeniedException.class, () -> documents.get(view.id()));

        authenticate(coworkerAccount, "SYSTEM_ADMIN", Set.of());
        assertThrows(AccessDeniedException.class, () -> documents.get(view.id()));

        authenticate(coworkerAccount, "DEPARTMENT_HEAD", Set.of("DOCUMENT_VIEW"), department);
        assertThrows(AccessDeniedException.class, () -> documents.get(view.id()));

        authenticate(actor, "GENERAL_MANAGER", Set.of("DOCUMENT_VIEW", "DOCUMENT_DOWNLOAD", "DOCUMENT_UPLOAD", "DOCUMENT_UPDATE", "DOCUMENT_SHARE", "DOCUMENT_DELETE"));
        documents.link(view.id(), new DocumentService.LinkRequest(DocumentResourceType.DEPARTMENT, department.id));
        authenticate(coworkerAccount, "DEPARTMENT_HEAD", Set.of("DOCUMENT_VIEW"), department);
        assertEquals(view.id(), documents.get(view.id()).id());

        Department other = new Department(); other.organization = department.organization; other.name = "Other"; other.code = "OO-" + suffix;
        other = departments.saveAndFlush(other);
        authenticate(coworkerAccount, "DEPARTMENT_HEAD", Set.of("DOCUMENT_VIEW"), other);
        assertThrows(AccessDeniedException.class, () -> documents.get(view.id()));
    }

    @Test void invalidFileIsRejectedAndDeactivationRetainsRows() {
        assertThrows(RuntimeException.class, () -> documents.upload(new DocumentService.UploadRequest("bad", null), file("bad.pdf", "not a pdf")));
        DocumentService.View view = upload("deactivate", "keep.txt", "retained");
        documents.deactivate(view.id());
        assertEquals(DocumentStatus.INACTIVE, documentRepository.findById(view.id()).orElseThrow().status);
        assertEquals(1, versions.findByDocumentIdOrderByVersionNumberDesc(view.id()).size());
        assertEquals(DocumentStatus.INACTIVE, documents.get(view.id()).status());
        assertEquals(1, documents.list(null, DocumentStatus.INACTIVE, null, null, 0, 20).getTotalElements());
        Employee otherEmployee = employee("OTHER-" + suffix, "other-" + suffix.toLowerCase(Locale.ROOT) + "@example.org");
        authenticate(account(otherEmployee), "EMPLOYEE", Set.of("DOCUMENT_VIEW"));
        assertThrows(AccessDeniedException.class, () -> documents.get(view.id()));
    }

    @Test void metadataAndAccessChangesWriteAppendOnlyAuditEvents() {
        DocumentService.View view = upload("audit", "audit.txt", "audit payload");
        documents.update(view.id(), new DocumentService.MetadataRequest("audit updated", "new description"));
        documents.link(view.id(), new DocumentService.LinkRequest(DocumentResourceType.DEPARTMENT, department.id));
        documents.unlink(view.id(), DocumentResourceType.DEPARTMENT, department.id);
        Employee recipient = employee("AUD-" + suffix, "audit-recipient-" + suffix.toLowerCase(Locale.ROOT) + "@example.org");
        documents.share(view.id(), new DocumentService.ShareRequest(recipient.id, DocumentPermission.READ));
        documents.revokeShare(view.id(), recipient.id, DocumentPermission.READ);
        documents.deactivate(view.id());

        for (String event : List.of("DOCUMENT_UPDATED", "DOCUMENT_ACCESS_CHANGED", "DOCUMENT_SHARED", "DOCUMENT_DEACTIVATED")) {
            assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM security_audit_events WHERE event_type=? AND details LIKE ?", Integer.class, event, "%documentId=" + view.id() + "%") > 0, event);
        }
    }

    @Test void databaseRollbackRemovesNewlyStoredFile() throws Exception {
        long filesBefore;
        try (var files = Files.list(STORAGE)) { filesBefore = files.count(); }
        UserAccount invalidActor = new UserAccount(); invalidActor.id = Long.MAX_VALUE; invalidActor.employee = employee;
        invalidActor.email = "invalid@example.org"; invalidActor.passwordHash = "test"; invalidActor.accountStatus = AccountStatus.ACTIVE;
        authenticate(invalidActor, "GENERAL_MANAGER", Set.of("DOCUMENT_UPLOAD"));

        assertThrows(RuntimeException.class, () -> documents.upload(new DocumentService.UploadRequest("rollback", null), file("rollback.txt", "rollback")));
        try (var files = Files.list(STORAGE)) { assertEquals(filesBefore, files.count()); }
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM documents WHERE title='rollback'", Integer.class));
    }

    private DocumentService.View upload(String title, String filename, String content) {
        return documents.upload(new DocumentService.UploadRequest(title, "description"), file(filename, content));
    }
    private MockMultipartFile file(String name, String content) { return new MockMultipartFile("file", name, "text/plain", content.getBytes(StandardCharsets.UTF_8)); }
    private Employee employee(String number, String email) {
        Employee e = new Employee(); e.employeeNumber = number; e.firstName = "Test"; e.lastName = "User"; e.email = email;
        e.employmentStatus = EmploymentStatus.ACTIVE; e.dateJoined = LocalDate.of(2020, 1, 1); return employees.saveAndFlush(e);
    }
    private UserAccount account(Employee e) {
        UserAccount a = new UserAccount(); a.employee = e; a.email = e.email; a.passwordHash = "test-hash"; a.accountStatus = AccountStatus.ACTIVE; return accounts.saveAndFlush(a);
    }
    private void authenticate(UserAccount account, String roleCode, Set<String> permissionCodes) {
        authenticate(account, roleCode, permissionCodes, null);
    }
    private void authenticate(UserAccount account, String roleCode, Set<String> permissionCodes, Department scope) {
        SystemRole role = new SystemRole(); role.code = roleCode;
        List<RolePermission> mappings = permissionCodes.stream().map(code -> { Permission permission = new Permission(); permission.code = code; RolePermission rp = new RolePermission(); rp.permission = permission; return rp; }).toList();
        role.rolePermissions = mappings;
        EmployeeRoleAssignment assignment = new EmployeeRoleAssignment(); assignment.role = role;
        assignment.department = scope;
        CurrentPrincipal principal = new CurrentPrincipal(account, List.of(assignment), scope == null ? Set.of() : Set.of(scope.id));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
    private static class PathHolder {
        static java.nio.file.Path root() { try { return Files.createTempDirectory("slecic-documents-it-"); } catch (Exception ex) { throw new IllegalStateException(ex); } }
    }
}
