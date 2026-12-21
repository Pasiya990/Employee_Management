package com.slecic.slecic_management.security.auth;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class BootstrapAdminRunner implements ApplicationRunner {

    private final SecuritySettings settings;
    private final BootstrapAdminService bootstrap;

    public BootstrapAdminRunner(SecuritySettings s, BootstrapAdminService b) {
        settings = s;
        bootstrap = b;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (
            settings.getBootstrapAdminEmail() != null &&
            !settings.getBootstrapAdminEmail().isBlank()
        ) bootstrap.bootstrap(
            settings.getBootstrapAdminEmail(),
            settings.getBootstrapAdminPassword()
        );
    }
}
