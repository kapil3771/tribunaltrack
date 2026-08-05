package com.tribunaltrack.identity.app;

import com.tribunaltrack.identity.domain.event.AuthenticationFailedEvent;
import com.tribunaltrack.identity.domain.event.UserAuthenticatedEvent;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.service.PasswordHasher;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.shared.exception.AuthenticationException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Authentication service (Blueprint §6 Identity {@code AuthenticationService}:
 * login/refresh/revoke). Verifies credentials, enforces account status, records
 * login, and delegates token issuance to {@link TokenService}. Publishes
 * success/failure domain events for audit (§9).
 *
 * <p>Credential and account-existence details are never leaked in the thrown
 * message — a single generic {@link AuthenticationException} covers unknown
 * username, bad password, and disabled/locked accounts.
 */
@Service
public class AuthenticationService {

    private static final String GENERIC_FAILURE = "Invalid credentials";

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final TokenService tokenService;
    private final ApplicationEventPublisher events;

    public AuthenticationService(
            UserRepository userRepository,
            PasswordHasher passwordHasher,
            TokenService tokenService,
            ApplicationEventPublisher events) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.tokenService = tokenService;
        this.events = events;
    }

    /** Authenticates username/password and issues a token pair. */
    @Transactional
    public TokenPair login(String rawUsername, String rawPassword) {
        Username username = parseUsername(rawUsername);
        User user = userRepository
                .findByUsername(username)
                .orElseThrow(() -> {
                    events.publishEvent(
                            new AuthenticationFailedEvent(username.value(), "unknown user"));
                    return new AuthenticationException(GENERIC_FAILURE);
                });

        if (!user.canAuthenticate()) {
            events.publishEvent(
                    new AuthenticationFailedEvent(username.value(), "account disabled or locked"));
            throw new AuthenticationException(GENERIC_FAILURE);
        }
        if (rawPassword == null || !passwordHasher.matches(rawPassword, user.password())) {
            events.publishEvent(
                    new AuthenticationFailedEvent(username.value(), "bad password"));
            throw new AuthenticationException(GENERIC_FAILURE);
        }

        user.recordLogin(Instant.now());
        User saved = userRepository.save(user);
        TokenPair tokens = tokenService.issueFor(saved);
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
        if (!user.canAuthenticate()) {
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

    private static Username parseUsername(String rawUsername) {
        try {
            return Username.of(rawUsername);
        } catch (ValidationException e) {
            // Malformed username is an auth failure, not a 400 — avoid user enumeration.
            throw new AuthenticationException(GENERIC_FAILURE);
        }
    }
}
