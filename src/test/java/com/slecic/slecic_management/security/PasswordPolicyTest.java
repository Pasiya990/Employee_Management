package com.slecic.slecic_management.security;

import static org.junit.jupiter.api.Assertions.*;

import com.slecic.slecic_management.common.exception.InvalidOperation;
import com.slecic.slecic_management.security.auth.PasswordPolicy;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    void acceptsLongPassphrase() {
        assertDoesNotThrow(() -> PasswordPolicy.validate("correct horse battery"));
    }

    @Test
    void rejectsShortAndCommonPasswords() {
        assertThrows(InvalidOperation.class, () -> PasswordPolicy.validate("short"));
        assertThrows(InvalidOperation.class, () -> PasswordPolicy.validate("passwordpassword"));
    }

    @Test
    void rejectsInputsBeyondBcryptByteLimit() {
        assertThrows(InvalidOperation.class, () -> PasswordPolicy.validate("é".repeat(37)));
    }
}
