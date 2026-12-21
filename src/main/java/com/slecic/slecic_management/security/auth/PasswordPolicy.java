package com.slecic.slecic_management.security.auth;

import com.slecic.slecic_management.common.exception.InvalidOperation;

public final class PasswordPolicy {

    private static final java.util.Set<String> COMMON = java.util.Set.of(
        "passwordpassword",
        "password1234",
        "123456789012",
        "qwertyuiop12",
        "letmeinletmein",
        "welcome12345"
    );

    private PasswordPolicy() {}

    public static void validate(String password) {
        if (
            password == null || password.isBlank() || password.length() < 12
        ) throw new InvalidOperation("Password must be at least 12 characters");
        if (
            password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
        ) throw new InvalidOperation("Password exceeds the safe BCrypt input limit");
        if (
            COMMON.contains(password.toLowerCase(java.util.Locale.ROOT))
        ) throw new InvalidOperation("Choose a less common password");
    }
}
