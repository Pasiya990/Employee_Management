package com.slecic.slecic_management.security.auth;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    public CurrentPrincipal require() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (
            a == null || !(a.getPrincipal() instanceof CurrentPrincipal p)
        ) throw new org.springframework.security.authentication.AuthenticationCredentialsNotFoundException(
            "Authentication required"
        );
        return p;
    }
}
