package com.slecic.slecic_management.employee;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.slecic.slecic_management.membership.MembershipService;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.auth.*;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.authorization.EmployeeAccessService;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

class EmployeeControllerTest {

    private EmployeeRepository employees;
    private MembershipService memberships;
    private EmployeeAccessService access;
    private UserAccountService accounts;
    private CurrentUserService current;
    private SecurityAuditService audit;
    private EmployeeController controller;

    @BeforeEach
    void setUp() {
        employees = mock(EmployeeRepository.class);
        memberships = mock(MembershipService.class);
        access = mock(EmployeeAccessService.class);
        accounts = mock(UserAccountService.class);
        current = mock(CurrentUserService.class);
        audit = mock(SecurityAuditService.class);
        controller = new EmployeeController(employees, memberships, access, accounts, current, audit);
        when(current.require()).thenReturn(principal());
    }

    @Test
    void createSavesEmployeeBeforeCreatingMembershipAndAuditsCreation() throws Exception {
        when(employees.save(any(Employee.class))).thenAnswer(invocation -> {
            Employee employee = invocation.getArgument(0);
            employee.id = 42L;
            return employee;
        });
        var body = new EmployeeController.Body(
            "E-42", "Sam", "Lee", "sam@example.org", null, "Analyst", EmploymentStatus.ACTIVE,
            LocalDate.of(2024, 1, 1), null, 7L
        );

        var response = controller.create(body);

        assertEquals(201, response.getStatusCode().value());
        assertEquals(42L, response.getBody().id());
        var order = inOrder(employees, memberships);
        order.verify(employees).save(any(Employee.class));
        order.verify(employees).flush();
        order.verify(memberships).createInitial(42L, 7L, body.dateJoined());
        verify(audit).record("EMPLOYEE_CREATED", 88L, null, 42L, "employeeNumber=E-42;departmentId=7");
        assertNotNull(EmployeeController.class.getMethod("create", EmployeeController.Body.class)
            .getAnnotation(Transactional.class));
    }

    @Test
    void membershipFailurePropagatesAndDoesNotWriteCreationAudit() {
        when(employees.save(any(Employee.class))).thenAnswer(invocation -> {
            Employee employee = invocation.getArgument(0);
            employee.id = 43L;
            return employee;
        });
        doThrow(new IllegalStateException("membership insert failed"))
            .when(memberships).createInitial(eq(43L), eq(7L), any(LocalDate.class));
        var body = new EmployeeController.Body(
            "E-43", "Sam", "Lee", "sam43@example.org", null, "Analyst", EmploymentStatus.ACTIVE,
            LocalDate.of(2024, 1, 1), null, 7L
        );

        assertThrows(IllegalStateException.class, () -> controller.create(body));
        verify(audit, never()).record(eq("EMPLOYEE_CREATED"), any(), any(), any(), any());
    }

    @Test
    void employeeUpdateAndStatusChangeWriteTheirAuditEvents() {
        Employee employee = employee(42L);
        when(employees.findById(42L)).thenReturn(Optional.of(employee));
        when(employees.save(any(Employee.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(employees.existsByEmployeeNumberAndIdNot(anyString(), anyLong())).thenReturn(false);
        when(employees.existsByEmailAndIdNot(anyString(), anyLong())).thenReturn(false);
        when(access.canManageEmployees()).thenReturn(true);

        controller.update(42L, new EmployeeController.UpdateBody(
            "E-42", "Sam", "Lee", "sam.new@example.org", null, "Lead Analyst",
            EmploymentStatus.ACTIVE, employee.dateJoined, null
        ));
        controller.status(42L, new EmployeeController.Status(EmploymentStatus.ON_LEAVE));

        verify(audit).record(eq("EMPLOYEE_UPDATED"), eq(88L), isNull(), eq(42L), contains("jobTitle=Lead Analyst"));
        verify(audit).record("EMPLOYMENT_STATUS_CHANGED", 88L, null, 42L, "from=ACTIVE;to=ON_LEAVE");
    }

    @Test
    void mutatingEndpointsRequireSystemAdminRole() throws Exception {
        var preAuthCreate = EmployeeController.class
            .getMethod("create", EmployeeController.Body.class)
            .getAnnotation(org.springframework.security.access.prepost.PreAuthorize.class);
        var preAuthUpdate = EmployeeController.class
            .getMethod("update", Long.class, EmployeeController.UpdateBody.class)
            .getAnnotation(org.springframework.security.access.prepost.PreAuthorize.class);
        var preAuthStatus = EmployeeController.class
            .getMethod("status", Long.class, EmployeeController.Status.class)
            .getAnnotation(org.springframework.security.access.prepost.PreAuthorize.class);
        var preAuthTransfer = EmployeeController.class
            .getMethod("transfer", Long.class, com.slecic.slecic_management.membership.MembershipService.Transfer.class)
            .getAnnotation(org.springframework.security.access.prepost.PreAuthorize.class);

        assertNotNull(preAuthCreate);
        assertEquals("hasAuthority('EMPLOYEE_CREATE') and hasRole('SYSTEM_ADMIN')", preAuthCreate.value());
        assertNotNull(preAuthUpdate);
        assertEquals("hasAuthority('EMPLOYEE_UPDATE') and hasRole('SYSTEM_ADMIN')", preAuthUpdate.value());
        assertNotNull(preAuthStatus);
        assertEquals("hasAuthority('EMPLOYEE_DEACTIVATE') and hasRole('SYSTEM_ADMIN')", preAuthStatus.value());
        assertNotNull(preAuthTransfer);
        assertEquals("hasAuthority('EMPLOYEE_UPDATE') and hasRole('SYSTEM_ADMIN')", preAuthTransfer.value());
    }

    private static Employee employee(Long id) {
        Employee employee = new Employee();
        employee.id = id;
        employee.employeeNumber = "E-" + id;
        employee.firstName = "Sam";
        employee.lastName = "Lee";
        employee.email = "sam@example.org";
        employee.employmentStatus = EmploymentStatus.ACTIVE;
        employee.dateJoined = LocalDate.of(2024, 1, 1);
        return employee;
    }

    private static CurrentPrincipal principal() {
        Employee employee = employee(12L);
        UserAccount account = new UserAccount();
        account.id = 88L;
        account.employee = employee;
        account.email = "admin@example.org";
        account.passwordHash = "hash";
        account.accountStatus = AccountStatus.ACTIVE;
        return new CurrentPrincipal(account, List.of(), java.util.Set.of());
    }
}
