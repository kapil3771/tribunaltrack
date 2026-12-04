package com.tribunaltrack.identity.app;

import com.tribunaltrack.identity.infra.security.IdentitySecurityProperties;
import com.tribunaltrack.shared.exception.RateLimitedException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * SEC-005 in-process login burst limiter (edge control).
 *
 * <p>This slows credential-stuffing bursts against a single instance. It is
 * explicitly <b>not</b> the primary control: the durable, multi-instance-safe
 * brute-force protection is the failed-login lockout on the {@code User}
 * aggregate. For a clustered deployment, terminate/limit at the reverse proxy as
 * well. The limiter fails closed (rejects) only after the configured number of
 * attempts inside the window, and windows roll automatically so it cannot cause
 * a permanent denial of service.
 */
@Component
public class LoginRateLimiter {

    private final boolean enabled;
    private final int maxAttempts;
    private final Duration window;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final java.util.function.Supplier<Instant> clock;

    @Autowired
    public LoginRateLimiter(IdentitySecurityProperties properties) {
        this(properties, Instant::now);
    }

    LoginRateLimiter(IdentitySecurityProperties properties, java.util.function.Supplier<Instant> clock) {
        IdentitySecurityProperties.RateLimit config = properties.rateLimit();
        this.enabled = config.enabled();
        this.maxAttempts = config.maxAttempts();
        this.window = config.window();
        this.clock = clock;
    }

    /** Registers an attempt and throws 429 when the window budget is exhausted. */
    public void check(String key) {
        if (!enabled || key == null || key.isBlank()) {
            return;
        }
        Instant now = clock.get();
        Window w = windows.compute(key, (k, existing) -> {
            if (existing == null || existing.expiresAt.isBefore(now)) {
                return new Window(now.plus(window), new AtomicInteger(1));
            }
            existing.count.incrementAndGet();
            return existing;
        });
        if (w.count.get() > maxAttempts) {
            throw new RateLimitedException("Too many login attempts; please retry later");
        }
    }

    /** Clears a caller's window after successful authentication. */
    public void reset(String key) {
        if (key != null) {
            windows.remove(key);
        }
    }

    private static final class Window {
        private final Instant expiresAt;
        private final AtomicInteger count;

        private Window(Instant expiresAt, AtomicInteger count) {
            this.expiresAt = expiresAt;
            this.count = count;
        }
    }
}
