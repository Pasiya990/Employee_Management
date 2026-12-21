package com.slecic.slecic_management.security.auth;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;

public final class EmailKey {

    private EmailKey() {}

    public static String of(String email) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(
                    email.trim().toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.UTF_8)
                )
            );
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
