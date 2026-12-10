package com.example.eventmaster.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain unit tests with a hand-moved clock: no Spring, no Docker. */
class LoginAttemptServiceTest {
    private static final String EMAIL = "organiser@example.com";

    private MutableClock clock;
    private LoginAttemptService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-12-10T10:00:00Z"));
        service = new LoginAttemptService(5, Duration.ofMinutes(15), clock);
    }

    @Test
    void locksOnTheFifthFailure() {
        for (int left = 4; left >= 1; left--) {
            assertThat(service.loginFailed(EMAIL)).isEqualTo(left);
            assertThat(service.isLocked(EMAIL)).isFalse();
        }
        assertThat(service.loginFailed(EMAIL)).isZero();
        assertThat(service.isLocked(EMAIL)).isTrue();
        assertThat(service.lockRemaining(EMAIL)).contains(Duration.ofMinutes(15));
    }

    @Test
    void unlocksAfterTheLockDurationAndStartsCountingAgain() {
        for (int i = 0; i < 5; i++) service.loginFailed(EMAIL);
        clock.advance(Duration.ofMinutes(15));

        assertThat(service.isLocked(EMAIL)).isFalse();
        assertThat(service.loginFailed(EMAIL)).isEqualTo(4);
    }

    @Test
    void successfulLoginClearsTheCount() {
        for (int i = 0; i < 4; i++) service.loginFailed(EMAIL);
        service.loginSucceeded(EMAIL);

        assertThat(service.loginFailed(EMAIL)).isEqualTo(4);
    }

    @Test
    void oldFailuresAreForgotten() {
        for (int i = 0; i < 4; i++) service.loginFailed(EMAIL);
        clock.advance(Duration.ofMinutes(16));

        assertThat(service.loginFailed(EMAIL)).isEqualTo(4);
        assertThat(service.isLocked(EMAIL)).isFalse();
    }

    @Test
    void emailIsMatchedCaseInsensitively() {
        for (int i = 0; i < 5; i++) service.loginFailed("Organiser@Example.com ");
        assertThat(service.isLocked(EMAIL)).isTrue();
    }

    @Test
    void otherAccountsAreNotAffected() {
        for (int i = 0; i < 5; i++) service.loginFailed(EMAIL);
        assertThat(service.isLocked("someone.else@example.com")).isFalse();
    }

    /** A clock the test moves forward by hand. */
    static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
