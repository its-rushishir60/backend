package com.clienttrack.auth.controller;

import com.clienttrack.auth.dto.AdminResponse;
import com.clienttrack.auth.dto.LoginRequest;
import com.clienttrack.auth.dto.PasswordRequest;
import com.clienttrack.auth.dto.ProfileRequest;
import com.clienttrack.auth.entity.Admin;
import com.clienttrack.auth.service.AuthService;
import com.clienttrack.common.response.ApiResponse;
import com.clienttrack.security.AdminPrincipal;
import com.clienttrack.security.AuthCookie;
import com.clienttrack.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final JwtService jwt;
    private final AuthCookie cookie;

    public AuthController(AuthService auth, JwtService jwt, AuthCookie cookie) {
        this.auth = auth;
        this.jwt = jwt;
        this.cookie = cookie;
    }

    @PostMapping("/login")
    ResponseEntity<ApiResponse<AdminResponse>> login(@Valid @RequestBody LoginRequest request) {
        return signedIn(auth.login(request.email(), request.password()));
    }

    @GetMapping("/me")
    ApiResponse<AdminResponse> me(@AuthenticationPrincipal AdminPrincipal principal) {
        return ApiResponse.of(AdminResponse.from(auth.get(principal.id())));
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@AuthenticationPrincipal AdminPrincipal principal) {
        if (principal != null) {
            auth.logout(principal.id());
        }
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie.clear()).build();
    }

    @PutMapping("/profile")
    ApiResponse<AdminResponse> profile(@AuthenticationPrincipal AdminPrincipal principal,
                                       @Valid @RequestBody ProfileRequest request) {
        return ApiResponse.of(AdminResponse.from(auth.updateProfile(principal.id(), request)));
    }

    /** Signs out other sessions and gives this one a fresh cookie. */
    @PutMapping("/password")
    ResponseEntity<ApiResponse<AdminResponse>> password(@AuthenticationPrincipal AdminPrincipal principal,
                                                        @Valid @RequestBody PasswordRequest request) {
        return signedIn(auth.changePassword(principal.id(), request));
    }

    private ResponseEntity<ApiResponse<AdminResponse>> signedIn(Admin admin) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.create(jwt.issue(admin), jwt.ttl()))
                .body(ApiResponse.of(AdminResponse.from(admin)));
    }
}
