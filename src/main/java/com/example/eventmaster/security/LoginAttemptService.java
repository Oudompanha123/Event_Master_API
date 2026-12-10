package com.example.eventmaster.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts failed logins per email and locks the account once it reaches the limit (5 by default)
 * for a while (15 minutes by default). A successful login clears the count.
 *
 * <p>Failures older than the lock duration are forgotten, so a few typos spread over weeks never
 * add up to a lock.
 *
 * <p>Kept in memory: a restart clears every count and lock, which is acceptable for slowing down
 * password guessing on a single instance.
 */
@Service
public class LoginAttemptService {
    private final int maxAttempts;
    private final Duration lockDuration;
    private final Clock clock;
    private final ConcurrentHashMap<String, Attempts> attempts = new ConcurrentHashMap<>();

    /** Failed attempts so far, the latest one, and when the lock ends (null while not locked). */
    private record Attempts(int failures, Instant lastFailure, Instant lockedUntil) {
    }

    @Autowired
    public LoginAttemptService(
            @Value("${app.security.login.max-attempts:5}") int maxAttempts,
            @Value("${app.security.login.lock-minutes:15}") long lockMinutes) {
        this(maxAttempts, Duration.ofMinutes(lockMinutes), Clock.systemUTC());
    }

    LoginAttemptService(int maxAttempts, Duration lockDuration, Clock clock) {
        this.maxAttempts = maxAttempts;
        this.lockDuration = lockDuration;
        this.clock = clock;
    }

    private static String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /** How long the account stays locked, or empty when it is not locked. */
    public Optional<Duration> lockRemaining(String email) {
        Attempts a = attempts.get(key(email));
        if (a == null || a.lockedUntil() == null) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        if (!now.isBefore(a.lockedUntil())) {
            // the lock is over: start counting again from zero
            attempts.remove(key(email), a);
            return Optional.empty();
        }
        return Optional.of(Duration.between(now, a.lockedUntil()));
    }

    public boolean isLocked(String email) {
        return lockRemaining(email).isPresent();
    }

    /** Records a wrong email or password. Returns the attempts left before the lock (0 = now locked). */
    public int loginFailed(String email) {
        Instant now = clock.instant();
        Attempts updated = attempts.compute(key(email), (k, a) -> {
            boolean fresh = a == null || a.lockedUntil() != null || isStale(a, now);
            int failures = (fresh ? 0 : a.failures()) + 1;
            Instant lockedUntil = failures >= maxAttempts ? now.plus(lockDuration) : null;
            return new Attempts(failures, now, lockedUntil);
        });
        return Math.max(0, maxAttempts - updated.failures());
    }

    public void loginSucceeded(String email) {
        attempts.remove(key(email));
    }

    private boolean isStale(Attempts a, Instant now) {
        return !now.isBefore(a.lastFailure().plus(lockDuration));
    }

    /** Drops ended locks and forgotten failures, so emails that were only guessed at do not stay in memory. */
    public void purgeExpired() {
        Instant now = clock.instant();
        attempts.entrySet().removeIf(e -> {
            Attempts a = e.getValue();
            return a.lockedUntil() != null ? !now.isBefore(a.lockedUntil()) : isStale(a, now);
        });
    }
}
