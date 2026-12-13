package com.tribunaltrack.identity.app;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tribunaltrack.identity.infra.security.IdentitySecurityProperties;
import com.tribunaltrack.shared.exception.RateLimitedException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class LoginRateLimiterTest {

    private static IdentitySecurityProperties props(int max, Duration window) {
        return new IdentitySecurityProperties(
                IdentitySecurityProperties.PasswordPolicy.defaults(),
                IdentitySecurityProperties.Lockout.defaults(),
                new IdentitySecurityProperties.RateLimit(true, max, window));
    }

    @Test
    void rejectsOnceTheWindowBudgetIsExhaustedAndRollsOver() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        LoginRateLimiter limiter = new LoginRateLimiter(props(3, Duration.ofMinutes(1)), now::get);

        for (int i = 0; i < 3; i++) {
            assertThatCode(() -> limiter.check("ip|alice")).doesNotThrowAnyException();
        }
        assertThatThrownBy(() -> limiter.check("ip|alice")).isInstanceOf(RateLimitedException.class);
        // A different caller is unaffected.
        assertThatCode(() -> limiter.check("ip|bob")).doesNotThrowAnyException();
        // The window rolls over so this can never be a permanent denial of service.
        now.set(now.get().plus(Duration.ofMinutes(2)));
        assertThatCode(() -> limiter.check("ip|alice")).doesNotThrowAnyException();
    }

    @Test
    void disabledLimiterNeverBlocks() {
        IdentitySecurityProperties disabled = new IdentitySecurityProperties(
                IdentitySecurityProperties.PasswordPolicy.defaults(),
                IdentitySecurityProperties.Lockout.defaults(),
                new IdentitySecurityProperties.RateLimit(false, 1, Duration.ofMinutes(1)));
        LoginRateLimiter limiter = new LoginRateLimiter(disabled);
        for (int i = 0; i < 50; i++) {
            assertThatCode(() -> limiter.check("ip|alice")).doesNotThrowAnyException();
        }
    }
}
