package com.slecic.slecic_management.security.auth;

import com.slecic.slecic_management.employee.*;
import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MeService {

    private final UserAccountRepository accounts;
    private final EmployeeRoleAssignmentRepository assignments;
    private final MembershipRepository memberships;
    private final CurrentUserService current;

    public MeService(
        UserAccountRepository a,
        EmployeeRoleAssignmentRepository r,
        MembershipRepository m,
        CurrentUserService c
    ) {
        accounts = a;
        assignments = r;
        memberships = m;
        current = c;
    }

    public record CurrentProfile(
        Long employeeId,
        String email,
        String firstName,
        String lastName,
        String employeeNumber,
        String jobTitle,
        String employmentStatus,
        DepartmentScope department,
        List<String> roles,
        List<String> permissions
    ) {}

    public record DepartmentScope(Long id, String name, String code) {}

    @Transactional(readOnly = true)
    public CurrentProfile me() {
        CurrentPrincipal p = current.require();
        UserAccount a = accounts.findById(p.accountId()).orElseThrow();
        Employee e = a.employee;
        var activeMemberships = memberships.findByEmployeeIdAndEndDateIsNull(e.id);
        DepartmentScope d = activeMemberships
            .stream()
            .findFirst()
            .map(m -> new DepartmentScope(m.department.id, m.department.name, m.department.code))
            .orElse(null);
        var active = assignments.findEffectiveForEmployee(e.id, LocalDate.now());
        var effective = new CurrentPrincipal(
            a,
            active,
            activeMemberships
                .stream()
                .map(m -> m.department.id)
                .collect(java.util.stream.Collectors.toSet())
        );
        return new CurrentProfile(
            e.id,
            a.email,
            e.firstName,
            e.lastName,
            e.employeeNumber,
            e.jobTitle,
            e.employmentStatus.name(),
            d,
            effective.roleCodes().stream().sorted().toList(),
            effective.permissionCodes().stream().sorted().toList()
        );
    }
}
