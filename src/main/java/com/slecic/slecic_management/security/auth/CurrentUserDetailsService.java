package com.slecic.slecic_management.security.auth;

import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.*;
import java.time.LocalDate;
import java.util.*;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CurrentUserDetailsService implements UserDetailsService {

    private final UserAccountRepository accounts;
    private final EmployeeRoleAssignmentRepository assignments;
    private final MembershipRepository memberships;

    public CurrentUserDetailsService(
        UserAccountRepository a,
        EmployeeRoleAssignmentRepository r,
        MembershipRepository m
    ) {
        accounts = a;
        assignments = r;
        memberships = m;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        UserAccount account = accounts
            .findByEmailIgnoreCase(email)
            .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        var active = assignments.findEffectiveForEmployee(account.employee.id, LocalDate.now());
        Set<Long> departments = new HashSet<>();
        memberships
            .findByEmployeeIdAndEndDateIsNull(account.employee.id)
            .forEach(x -> departments.add(x.department.id));
        return new CurrentPrincipal(account, active, departments);
    }
}
