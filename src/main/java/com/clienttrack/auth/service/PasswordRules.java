package com.clienttrack.auth.service;

import java.nio.charset.StandardCharsets;

public final class PasswordRules {

    private PasswordRules() {
    }

    /** Returns why the password is unacceptable, or null when it is fine. */
    public static String problem(String password) {
        if (password == null || password.length() < 12) {
            return "Password must be at least 12 characters";
        }
        // BCrypt cannot use more than 72 bytes.
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            return "Password must be at most 72 bytes";
        }
        return null;
    }
}
