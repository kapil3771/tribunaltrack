package com.tribunaltrack.identity.app;

import static org.assertj.core.api.Assertions.assertThat;

import com.tribunaltrack.identity.domain.model.Permission;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.vo.HashedPassword;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.identity.domain.vo.Username;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** SEC-005: durable failed-login lockout on the {@link User} aggregate. */
class UserLockoutTest {

    private static User user() {
        Permission read = Permission.rehydrate(1L, PermissionCode.of("USER_READ"), "read");
        Role role = Role.rehydrate(2L, RoleName.of("IO"), "IO", Set.of(read));
        return User.rehydrate(
                7L, Username.of("alice"), HashedPassword.ofHash("$2a$10$hash"), "Alice",
                "alice@example.test", role, true, false, null, 0, null);
    }

    @Test
    void temporaryLockoutAppliesAtThresholdAndAutoExpires() {
        User user = user();
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        Duration lock = Duration.ofMinutes(15);

        user.registerFailedLogin(3, lock, t0);
        user.registerFailedLogin(3, lock, t0);
        assertThat(user.canAuthenticateAt(t0)).isTrue();
        assertThat(user.failedLoginAttempts()).isEqualTo(2);

        user.registerFailedLogin(3, lock, t0);
        assertThat(user.lockedUntil()).isEqualTo(t0.plus(lock));
        assertThat(user.canAuthenticateAt(t0)).isFalse();
        // Still locked just before expiry, allowed after.
        assertThat(user.canAuthenticateAt(t0.plus(lock).minusSeconds(1))).isFalse();
        assertThat(user.canAuthenticateAt(t0.plus(lock).plusSeconds(1))).isTrue();

        user.clearExpiredLockout(t0.plus(lock).plusSeconds(1));
        assertThat(user.lockedUntil()).isNull();
        assertThat(user.failedLoginAttempts()).isZero();
    }

    @Test
    void successfulLoginAndAdminUnlockBothClearTemporaryState() {
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        User a = user();
        a.registerFailedLogin(1, Duration.ofMinutes(5), t0);
        a.recordLogin(t0.plusSeconds(1));
        assertThat(a.lockedUntil()).isNull();
        assertThat(a.failedLoginAttempts()).isZero();

        User b = user();
        b.registerFailedLogin(1, Duration.ofMinutes(5), t0);
        b.lock();
        b.unlock();
        assertThat(b.isLocked()).isFalse();
        assertThat(b.lockedUntil()).isNull();
        assertThat(b.failedLoginAttempts()).isZero();
    }
}
