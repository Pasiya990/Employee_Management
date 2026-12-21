package com.slecic.slecic_management.security.auth;

import org.springframework.security.core.session.*;
import org.springframework.stereotype.Service;

@Service
public class SessionRevocationService {

    private final SessionRegistry registry;

    public SessionRevocationService(SessionRegistry r) {
        registry = r;
    }

    public void revoke(CurrentPrincipal p) {
        for (SessionInformation session : registry.getAllSessions(p, false)) session.expireNow();
    }
}
