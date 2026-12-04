package com.tribunaltrack.identity.app;

import com.tribunaltrack.identity.domain.event.AuthenticationFailedEvent;
import com.tribunaltrack.identity.domain.event.UserAuthenticatedEvent;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.service.PasswordHasher;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.identity.infra.security.IdentitySecurityProperties;
import com.tribunaltrack.shared.exception.AuthenticationException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authentication service (Blueprint §6 Identity {@code AuthenticationService}:
 * login/refresh/revoke). Verifies credentials, enforces account status and the
 * SEC-005 failed-login lockout, records login, and delegates token issuance to
 * {@link TokenService}. Publishes success/failure domain events for audit (§9).
 *
 * <p>Credential and account-existence details are never leaked in the thrown
 * message — a single generic {@link AuthenticationException} covers unknown
 * username, bad password, and disabled/locked accounts. Failures are committed
 * ({@code noRollbackFor}) so the failed-attempt counter and its audit survive
 * the 401.
 */
@Service
public class AuthenticationService {

    private static final String GENERIC_FAILURE = "Invalid credentials";

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final TokenService tokenService;
    private final LoginRateLimiter rateLimiter;
    private final IdentitySecurityProperties.Lockout lockout;
    private final ApplicationEventPublisher events;

    public AuthenticationService(
            UserRepository userRepository,
            PasswordHasher passwordHasher,
            TokenService tokenService,
            LoginRateLimiter rateLimiter,
            IdentitySecurityProperties securityProperties,
            ApplicationEventPublisher events) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.tokenService = tokenService;
        this.rateLimiter = rateLimiter;
        this.lockout = securityProperties.lockout();
        this.events = events;
    }

    /** Authenticates username/password (no caller identity available). */
    public TokenPair login(String rawUsername, String rawPassword) {
        return login(rawUsername, rawPassword, "unknown");
    }

    /**
     * Authenticates username/password and issues a token pair. {@code clientKey}
     * is an opaque caller discriminator (e.g. remote address) used only for the
     * in-process rate limiter.
     */
    @Transactional(noRollbackFor = AuthenticationException.class)
    public TokenPair login(String rawUsername, String rawPassword, String clientKey) {
        String rateKey = rateKey(rawUsername, clientKey);
        rateLimiter.check(rateKey);

        Instant now = Instant.now();
        Username username = parseUsername(rawUsername);
        User user = userRepository
                .findByUsername(username)
                .orElseThrow(() -> {
                    events.publishEvent(
                            new AuthenticationFailedEvent(username.value(), "unknown user"));
                    return new AuthenticationException(GENERIC_FAILURE);
                });

        user.clearExpiredLockout(now);
        if (!user.canAuthenticateAt(now)) {
            events.publishEvent(
                    new AuthenticationFailedEvent(username.value(), "account disabled or locked"));
            throw new AuthenticationException(GENERIC_FAILURE);
        }
        if (rawPassword == null || !passwordHasher.matches(rawPassword, user.password())) {
            boolean wasLocked = user.lockedUntil() != null && user.lockedUntil().isAfter(now);
            user.registerFailedLogin(lockout.maxFailedAttempts(), lockout.lockDuration(), now);
            boolean nowLocked = user.lockedUntil() != null && user.lockedUntil().isAfter(now);
            userRepository.save(user);
            String reason = (!wasLocked && nowLocked)
                    ? "bad password; lockout applied after "
                            + lockout.maxFailedAttempts() + " failed attempts"
                    : "bad password";
            events.publishEvent(new AuthenticationFailedEvent(username.value(), reason));
            throw new AuthenticationException(GENERIC_FAILURE);
        }

        user.recordLogin(now);
        User saved = userRepository.save(user);
        TokenPair tokens = tokenService.issueFor(saved);
        rateLimiter.reset(rateKey);
        events.publishEvent(new UserAuthenticatedEvent(saved.id(), saved.username().value()));
        return tokens;
    }

    /** Rotates a refresh token, re-checking that the bound account may still authenticate. */
    @Transactional
    public TokenPair refresh(String presentedRefreshToken) {
        if (presentedRefreshToken == null || presentedRefreshToken.isBlank()) {
            throw new AuthenticationException("Refresh token is required");
        }
        Long userId = tokenService.resolveUserId(presentedRefreshToken);
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new AuthenticationException("Refresh token is invalid"));
        if (!user.canAuthenticateAt(Instant.now())) {
            tokenService.revokeAllForUser(userId);
            throw new AuthenticationException("Account may no longer authenticate");
        }
        return tokenService.rotate(presentedRefreshToken, user);
    }

    /** Logs out by revoking the presented refresh token. */
    @Transactional
    public void logout(String presentedRefreshToken) {
        if (presentedRefreshToken != null && !presentedRefreshToken.isBlank()) {
            tokenService.revoke(presentedRefreshToken);
        }
    }

    private static String rateKey(String rawUsername, String clientKey) {
        String user = rawUsername == null ? "" : rawUsername.toLowerCase(java.util.Locale.ROOT).trim();
        String client = clientKey == null || clientKey.isBlank() ? "unknown" : clientKey;
        return client + "|" + user;
    }

    private static Username parseUsername(String rawUsername) {
        try {
            return Username.of(rawUsername);
        } catch (ValidationException e) {
            // Malformed username is an auth failure, not a 400 — avoid user enumeration.
            throw new AuthenticationException(GENERIC_FAILURE);
        }
    }
}
