package com.slecic.slecic_management.membership;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

import com.slecic.slecic_management.common.exception.InvalidOperation;
import com.slecic.slecic_management.department.Department;
import com.slecic.slecic_management.department.DepartmentRepository;
import com.slecic.slecic_management.employee.Employee;
import com.slecic.slecic_management.employee.EmployeeRepository;
import com.slecic.slecic_management.security.audit.SecurityAuditService;
import com.slecic.slecic_management.security.auth.CurrentPrincipal;
import com.slecic.slecic_management.security.auth.CurrentUserService;
import com.slecic.slecic_management.security.account.UserAccount;
import com.slecic.slecic_management.security.account.AccountStatus;
import com.slecic.slecic_management.security.assignment.EmployeeRoleAssignment;
import com.slecic.slecic_management.security.role.SystemRole;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MembershipServiceTest {

    @Mock
    EmployeeRepository employees;

    @Mock
    DepartmentRepository departments;

    @Mock
    MembershipRepository memberships;

    @Mock CurrentUserService currentUser;
    @Mock SecurityAuditService audit;

    @InjectMocks
    MembershipService service;

    Employee employee;
    Department currentDepartment;
    Department nextDepartment;
    EmployeeDepartmentMembership current;

    @BeforeEach
    void setUp() {
        employee = new Employee();
        employee.id = 10L;
        employee.dateJoined = LocalDate.of(2020, 1, 1);
        var account = new UserAccount();
        account.id = 99L;
        account.employee = employee;
        account.email = "actor@example.org";
        account.passwordHash = "hash";
        account.accountStatus = AccountStatus.ACTIVE;
        lenient().when(currentUser.require()).thenReturn(
            new CurrentPrincipal(account, List.of(), java.util.Set.of())
        );
        currentDepartment = department(1L, "OPS");
        nextDepartment = department(2L, "FIN");
        current = new EmployeeDepartmentMembership();
        current.id = 20L;
        current.employee = employee;
        current.department = currentDepartment;
        current.startDate = LocalDate.of(2024, 1, 1);
        current.primary = true;
        when(employees.lockById(10L)).thenReturn(Optional.of(employee));
        when(departments.findById(2L)).thenReturn(Optional.of(nextDepartment));
        lenient().when(memberships.findCurrentForUpdate(10L)).thenReturn(Optional.of(current));
        lenient()
            .when(memberships.findByEmployeeIdOrderByStartDateDesc(10L))
            .thenReturn(List.of(current));
    }

    @Test
    void transferClosesOldMembershipAndCreatesReasonedCurrentMembership() {
        var date = LocalDate.of(2025, 2, 1);
        var result = service.transfer(
            10L,
            new MembershipService.Transfer(2L, date, "Reassignment")
        );

        assertEquals(date.minusDays(1), current.endDate);
        assertTrue(result.current());
        assertEquals("FIN", result.departmentCode());
        ArgumentCaptor<EmployeeDepartmentMembership> created = ArgumentCaptor.forClass(
            EmployeeDepartmentMembership.class
        );
        verify(memberships).save(current);
        verify(memberships).saveAndFlush(created.capture());
        assertEquals(employee, created.getValue().employee);
        assertEquals(nextDepartment, created.getValue().department);
        assertEquals(date, created.getValue().startDate);
        assertTrue(created.getValue().primary);
        assertEquals("Reassignment", created.getValue().transferReason);
        verify(audit).record(eq("EMPLOYEE_DEPARTMENT_TRANSFERRED"), eq(99L), isNull(), eq(10L), contains("transferDate=2025-02-01"));
    }

    @Test
    void transferRejectsInactiveDepartmentWithoutClosingCurrentMembership() {
        nextDepartment.active = false;
        assertThrows(InvalidOperation.class, () ->
            service.transfer(10L, new MembershipService.Transfer(2L, LocalDate.of(2025, 2, 1), ""))
        );
        assertNull(current.endDate);
        verify(memberships, never()).save(any());
    }

    @Test
    void transferRejectsOverlapBeforeMutatingCurrentMembership() {
        var historical = new EmployeeDepartmentMembership();
        historical.id = 19L;
        historical.startDate = LocalDate.of(2023, 1, 1);
        historical.endDate = LocalDate.of(2025, 2, 1);
        when(memberships.findByEmployeeIdOrderByStartDateDesc(10L)).thenReturn(
            List.of(current, historical)
        );

        assertThrows(InvalidOperation.class, () ->
            service.transfer(
                10L,
                new MembershipService.Transfer(2L, LocalDate.of(2025, 2, 1), null)
            )
        );
        assertNull(current.endDate);
        verify(memberships, never()).save(any());
    }

    @Test
    void transferRejectsDateOutsideEmploymentPeriod() {
        employee.dateLeft = LocalDate.of(2025, 1, 31);
        assertThrows(InvalidOperation.class, () ->
            service.transfer(
                10L,
                new MembershipService.Transfer(2L, LocalDate.of(2025, 2, 1), null)
            )
        );
        assertNull(current.endDate);
        verify(memberships, never()).save(any());
    }

    @Test
    void createInitialMembershipUsesJoinDateAndPrimaryFlag() {
        when(departments.findById(2L)).thenReturn(Optional.of(nextDepartment));
        when(memberships.findCurrentForUpdate(10L)).thenReturn(Optional.empty());
        when(memberships.findByEmployeeIdOrderByStartDateDesc(10L)).thenReturn(List.of());
        service.createInitial(10L, 2L, employee.dateJoined);

        ArgumentCaptor<EmployeeDepartmentMembership> created = ArgumentCaptor.forClass(
            EmployeeDepartmentMembership.class
        );
        verify(memberships).save(created.capture());
        assertEquals(employee, created.getValue().employee);
        assertEquals(nextDepartment, created.getValue().department);
        assertEquals(employee.dateJoined, created.getValue().startDate);
        assertTrue(created.getValue().primary);
    }

    @Test
    void createInitialRejectsInactiveDepartment() {
        nextDepartment.active = false;
        assertThrows(InvalidOperation.class, () ->
            service.createInitial(10L, 2L, employee.dateJoined)
        );
        verify(memberships, never()).save(any());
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
