package com.clienttrack.auth.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptsTest {

    private Instant now = Instant.parse("2026-01-01T00:00:00Z");

    private final Clock clock = new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    };

    private final LoginAttempts attempts = new LoginAttempts(clock);

    @Test
    void locksAfterFiveFailuresAndUnlocksLater() {
        for (int i = 0; i < 4; i++) {
            attempts.failed("a@example.invalid");
        }
        assertThat(attempts.isLocked("a@example.invalid")).isFalse();
        attempts.failed("a@example.invalid");
        assertThat(attempts.isLocked("a@example.invalid")).isTrue();

        now = now.plus(Duration.ofMinutes(16));
        assertThat(attempts.isLocked("a@example.invalid")).isFalse();
    }

    @Test
    void successResetsTheCount() {
        for (int i = 0; i < 4; i++) {
            attempts.failed("b@example.invalid");
        }
        attempts.succeeded("b@example.invalid");
        attempts.failed("b@example.invalid");
        assertThat(attempts.isLocked("b@example.invalid")).isFalse();
    }
}
