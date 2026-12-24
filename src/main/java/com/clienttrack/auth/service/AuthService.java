package com.clienttrack.auth.service;

import com.clienttrack.auth.dto.PasswordRequest;
import com.clienttrack.auth.dto.ProfileRequest;
import com.clienttrack.auth.entity.Admin;
import com.clienttrack.auth.repository.AdminRepository;
import com.clienttrack.common.exception.ApiException;
import com.clienttrack.common.exception.BusinessRuleException;
import com.clienttrack.common.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class AuthService {

    private final AdminRepository admins;
    private final PasswordEncoder encoder;
    private final LoginAttempts attempts;
    /** Compared against when the email is unknown, so both failures take as long. */
    private final String dummyHash;

    public AuthService(AdminRepository admins, PasswordEncoder encoder, LoginAttempts attempts) {
        this.admins = admins;
        this.encoder = encoder;
        this.attempts = attempts;
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
    }

    public static String normaliseEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public Admin login(String email, String password) {
        String key = normaliseEmail(email);
        if (attempts.isLocked(key)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS",
                    "Too many failed attempts. Try again in 15 minutes.");
        }
        Admin admin = admins.findByEmail(key).orElse(null);
        boolean matches = encoder.matches(password, admin == null ? dummyHash : admin.getPassword());
        if (admin == null || !matches) {
            attempts.failed(key);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Wrong email or password");
        }
        attempts.succeeded(key);
        return admin;
    }

    @Transactional(readOnly = true)
    public Admin get(Long id) {
        return admins.findById(id).orElseThrow(() -> new ResourceNotFoundException("Admin", id));
    }

    public void logout(Long id) {
        Admin admin = get(id);
        admin.setTokenVersion(admin.getTokenVersion() + 1);
    }

    public Admin updateProfile(Long id, ProfileRequest request) {
        Admin admin = get(id);
        String email = normaliseEmail(request.email());
        if (!email.equals(admin.getEmail())) {
            requireCurrentPassword(admin, request.currentPassword());
            admin.setEmail(email);
        }
        admin.setName(request.name().trim());
        return admin;
    }

    public Admin changePassword(Long id, PasswordRequest request) {
        Admin admin = get(id);
        requireCurrentPassword(admin, request.currentPassword());
        String problem = PasswordRules.problem(request.newPassword());
        if (problem != null) {
            throw new BusinessRuleException("WEAK_PASSWORD", problem);
        }
        admin.setPassword(encoder.encode(request.newPassword()));
        admin.setTokenVersion(admin.getTokenVersion() + 1);
        return admin;
    }

    /** 422 rather than 401: the session is fine, only this form is wrong. */
    private void requireCurrentPassword(Admin admin, String password) {
        if (password == null || !encoder.matches(password, admin.getPassword())) {
            throw new BusinessRuleException("WRONG_PASSWORD", "Current password is incorrect");
        }
    }
}
