package com.clienttrack.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class AuthCookie {

    public static final String NAME = "ct_token";

    private final boolean secure;

    public AuthCookie(@Value("${app.cookie.secure}") boolean secure) {
        this.secure = secure;
    }

    public String create(String token, Duration ttl) {
        return build(token, ttl);
    }

    public String clear() {
        return build("", Duration.ZERO);
    }

    private String build(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path("/")
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
