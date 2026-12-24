package com.clienttrack.auth.service;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Slows password guessing: five failures lock an email for 15 minutes. Held in memory. */
@Component
public class LoginAttempts {

    static final int LIMIT = 5;
    static final Duration LOCK = Duration.ofMinutes(15);

    private record Failures(int count, Instant last) {
    }

    private final Map<String, Failures> failures = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttempts() {
        this(Clock.systemUTC());
    }

    LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    public boolean isLocked(String email) {
        Failures f = current(email);
        return f != null && f.count() >= LIMIT;
    }

    public void failed(String email) {
        // Drop stale entries so made-up emails cannot grow the map for ever.
        failures.values().removeIf(this::expired);
        failures.merge(email, new Failures(1, clock.instant()),
                (old, one) -> new Failures(old.count() + 1, one.last()));
    }

    public void succeeded(String email) {
        failures.remove(email);
    }

    private Failures current(String email) {
        Failures f = failures.get(email);
        return f == null || expired(f) ? null : f;
    }

    private boolean expired(Failures f) {
        return f.last().plus(LOCK).isBefore(clock.instant());
    }
}
