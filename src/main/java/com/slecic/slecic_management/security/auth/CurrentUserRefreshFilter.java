package com.slecic.slecic_management.security.auth;

import com.slecic.slecic_management.membership.*;
import com.slecic.slecic_management.security.account.*;
import com.slecic.slecic_management.security.assignment.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.LocalDate;
import java.util.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class CurrentUserRefreshFilter extends OncePerRequestFilter {

    private final UserAccountRepository accounts;
    private final EmployeeRoleAssignmentRepository assignments;
    private final MembershipRepository memberships;
    private final SessionRevocationService sessions;

    public CurrentUserRefreshFilter(
        UserAccountRepository a,
        EmployeeRoleAssignmentRepository r,
        MembershipRepository m,
        SessionRevocationService s
    ) {
        accounts = a;
        assignments = r;
        memberships = m;
        sessions = s;
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain chain
    ) throws ServletException, IOException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (
            auth != null &&
            auth.isAuthenticated() &&
            auth.getPrincipal() instanceof CurrentPrincipal old
        ) {
            var account = accounts.findById(old.accountId()).orElse(null);
            if (account == null) {
                SecurityContextHolder.clearContext();
            } else {
                Set<Long> deptIds = new HashSet<>();
                memberships
                    .findByEmployeeIdAndEndDateIsNull(account.employee.id)
                    .forEach(m -> deptIds.add(m.department.id));
                CurrentPrincipal refreshed = new CurrentPrincipal(
                    account,
                    assignments.findEffectiveForEmployee(account.employee.id, LocalDate.now()),
                    deptIds
                );
                if (!refreshed.isEnabled()) {
                    sessions.revoke(old);
                    SecurityContextHolder.clearContext();
                } else {
                    var updated = new UsernamePasswordAuthenticationToken(
                        refreshed,
                        null,
                        refreshed.getAuthorities()
                    );
                    updated.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(updated);
                }
            }
        }
        chain.doFilter(request, response);
    }
}
