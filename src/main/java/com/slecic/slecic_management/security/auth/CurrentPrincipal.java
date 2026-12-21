package com.slecic.slecic_management.security.auth;

import com.slecic.slecic_management.security.account.*;
import java.util.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class CurrentPrincipal implements UserDetails {

    private final Long accountId, employeeId;
    private final String email, passwordHash;
    private final boolean enabled;
    private final Set<String> roleCodes, permissionCodes;
    private final Set<Long> departmentIds;
    private final Collection<GrantedAuthority> authorities;

    public CurrentPrincipal(
        UserAccount account,
        Collection<com.slecic.slecic_management.security.assignment.EmployeeRoleAssignment> assignments,
        Set<Long> currentDepartmentIds
    ) {
        this.accountId = account.id;
        this.employeeId = account.employee.id;
        this.email = account.email;
        this.passwordHash = account.passwordHash;
        this.enabled =
            account.accountStatus == AccountStatus.ACTIVE &&
            account.employee.employmentStatus ==
                com.slecic.slecic_management.employee.EmploymentStatus.ACTIVE;
        Set<String> roles = new TreeSet<>(),
            perms = new TreeSet<>();
        Set<Long> scopes = new TreeSet<>();
        for (var a : assignments) {
            boolean scopeValid =
                a.department == null || currentDepartmentIds.contains(a.department.id);
            if (!scopeValid) continue;
            roles.add(a.role.code);
            if (a.role.code.equals("DEPARTMENT_HEAD") && a.department != null) scopes.add(
                a.department.id
            );
            else if (a.department == null) scopes.add(0L);
            for (var rp : a.role.rolePermissions) perms.add(rp.permission.code);
        }
        this.roleCodes = Set.copyOf(roles);
        this.permissionCodes = Set.copyOf(perms);
        this.departmentIds = Set.copyOf(scopes);
        List<GrantedAuthority> auth = new ArrayList<>();
        perms.forEach(x -> auth.add(new SimpleGrantedAuthority(x)));
        roles.forEach(x -> auth.add(new SimpleGrantedAuthority("ROLE_" + x)));
        this.authorities = List.copyOf(auth);
    }

    public Long accountId() {
        return accountId;
    }

    public Long employeeId() {
        return employeeId;
    }

    public String email() {
        return email;
    }

    public Set<String> roleCodes() {
        return roleCodes;
    }

    public Set<String> permissionCodes() {
        return permissionCodes;
    }

    public Set<Long> departmentIds() {
        return departmentIds;
    }

    public boolean isOrganizationWide() {
        return roleCodes.contains("CHAIRMAN") || roleCodes.contains("GENERAL_MANAGER");
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CurrentPrincipal p && Objects.equals(accountId, p.accountId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(accountId);
    }
}
