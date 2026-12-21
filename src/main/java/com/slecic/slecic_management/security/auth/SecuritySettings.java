package com.slecic.slecic_management.security.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public class SecuritySettings {

    private String allowedOrigins = "http://localhost:5173";
    private boolean mailEnabled = false;
    private String frontendBaseUrl = "http://localhost:5173";
    private String mailFrom = "no-reply@slecic.lk";
    private String bootstrapAdminEmail = "";
    private String bootstrapAdminPassword = "";

    public String getAllowedOrigins() {
        return allowedOrigins;
    }

    public void setAllowedOrigins(String v) {
        allowedOrigins = v;
    }

    public boolean isMailEnabled() {
        return mailEnabled;
    }

    public void setMailEnabled(boolean v) {
        mailEnabled = v;
    }

    public String getFrontendBaseUrl() {
        return frontendBaseUrl;
    }

    public void setFrontendBaseUrl(String v) {
        frontendBaseUrl = v;
    }

    public String getMailFrom() {
        return mailFrom;
    }

    public void setMailFrom(String v) {
        mailFrom = v;
    }

    public String getBootstrapAdminEmail() {
        return bootstrapAdminEmail;
    }

    public void setBootstrapAdminEmail(String v) {
        bootstrapAdminEmail = v;
    }

    public String getBootstrapAdminPassword() {
        return bootstrapAdminPassword;
    }

    public void setBootstrapAdminPassword(String v) {
        bootstrapAdminPassword = v;
    }
}
