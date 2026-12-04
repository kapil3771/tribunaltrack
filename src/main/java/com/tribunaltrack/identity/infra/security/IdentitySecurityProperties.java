package com.tribunaltrack.identity.infra.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * SEC-005 identity security policy (password policy, brute-force lockout and
 * login rate limiting). Every value is environment-overridable; the defaults
 * here are safe for local development and are not secrets.
 *
 * @param passwordPolicy password complexity/length policy applied to
 *                       provisioning and administrative password reset
 * @param lockout        durable failed-login lockout policy (temporary, auto-expiring)
 * @param rateLimit      in-process login burst limiter (edge control; the durable
 *                       {@code lockout} is the primary, multi-instance-safe control)
 */
@ConfigurationProperties(prefix = "security.identity")
public record IdentitySecurityProperties(
        PasswordPolicy passwordPolicy, Lockout lockout, RateLimit rateLimit) {

    public IdentitySecurityProperties {
        passwordPolicy = passwordPolicy == null ? PasswordPolicy.defaults() : passwordPolicy;
        lockout = lockout == null ? Lockout.defaults() : lockout;
        rateLimit = rateLimit == null ? RateLimit.defaults() : rateLimit;
    }

    /** Password complexity policy. */
    public record PasswordPolicy(
            Integer minLength,
            Integer maxLength,
            Boolean requireUpper,
            Boolean requireLower,
            Boolean requireDigit,
            Boolean requireSpecial) {

        public static PasswordPolicy defaults() {
            return new PasswordPolicy(10, 128, false, true, true, true);
        }

        public PasswordPolicy {
            minLength = minLength == null ? 10 : Math.max(1, minLength);
            maxLength = maxLength == null ? 128 : Math.max(minLength, maxLength);
            requireUpper = requireUpper != null && requireUpper;
            requireLower = requireLower == null || requireLower;
            requireDigit = requireDigit == null || requireDigit;
            requireSpecial = requireSpecial == null || requireSpecial;
        }
    }

    /** Durable failed-login lockout policy. */
    public record Lockout(Integer maxFailedAttempts, Duration lockDuration) {

        public static Lockout defaults() {
            return new Lockout(5, Duration.ofMinutes(15));
        }

        public Lockout {
            maxFailedAttempts = maxFailedAttempts == null || maxFailedAttempts < 1 ? 5 : maxFailedAttempts;
            lockDuration = lockDuration == null || lockDuration.isNegative() || lockDuration.isZero()
                    ? Duration.ofMinutes(15)
                    : lockDuration;
        }
    }

    /** In-process login burst limiter policy. */
    public record RateLimit(Boolean enabled, Integer maxAttempts, Duration window) {

        public static RateLimit defaults() {
            return new RateLimit(true, 20, Duration.ofMinutes(1));
        }

        public RateLimit {
            enabled = enabled == null || enabled;
            maxAttempts = maxAttempts == null || maxAttempts < 1 ? 20 : maxAttempts;
            window = window == null || window.isNegative() || window.isZero()
                    ? Duration.ofMinutes(1)
                    : window;
        }
    }
}
