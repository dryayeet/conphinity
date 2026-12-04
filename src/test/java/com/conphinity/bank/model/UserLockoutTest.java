package com.conphinity.bank.model;

import com.conphinity.bank.model.entity.User;
import com.conphinity.bank.model.enums.Role;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class UserLockoutTest {

    private final Instant t0 = Instant.parse("2026-12-01T10:00:00Z");
    private final Duration fifteen = Duration.ofMinutes(15);

    @Test
    void fifthConsecutiveFailureStartsAFifteenMinuteLockout() {
        User user = new User("a@test.local", "hash", Role.CUSTOMER);
        for (int i = 0; i < 4; i++) {
            assertThat(user.recordFailedLogin(t0, 5, fifteen)).isFalse();
        }
        assertThat(user.recordFailedLogin(t0, 5, fifteen)).isTrue();
        assertThat(user.isLockedAt(t0.plus(Duration.ofMinutes(14)))).isTrue();
        assertThat(user.isLockedAt(t0.plus(fifteen))).isFalse();
    }

    @Test
    void expiredLockResetsTheCounterSoOneFailureDoesNotRelock() {
        User user = new User("b@test.local", "hash", Role.CUSTOMER);
        for (int i = 0; i < 5; i++) {
            user.recordFailedLogin(t0, 5, fifteen);
        }
        Instant later = t0.plus(Duration.ofMinutes(16));
        assertThat(user.recordFailedLogin(later, 5, fifteen)).isFalse();
        assertThat(user.isLockedAt(later)).isFalse();
    }

    @Test
    void successfulLoginClearsTheCounterAndTheLock() {
        User user = new User("c@test.local", "hash", Role.CUSTOMER);
        for (int i = 0; i < 5; i++) {
            user.recordFailedLogin(t0, 5, fifteen);
        }
        Instant afterLock = t0.plus(Duration.ofMinutes(20));
        user.recordSuccessfulLogin(afterLock);
        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.isLockedAt(afterLock)).isFalse();
        assertThat(user.getLockedUntil()).isNull();
    }
}
