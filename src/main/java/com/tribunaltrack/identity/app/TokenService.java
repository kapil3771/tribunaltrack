package com.tribunaltrack.identity.app;

import com.tribunaltrack.identity.app.port.AccessTokenService;
import com.tribunaltrack.identity.app.port.IssuedAccessToken;
import com.tribunaltrack.identity.app.port.RefreshTokenFactory;
import com.tribunaltrack.identity.domain.model.RefreshToken;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.RefreshTokenRepository;
import com.tribunaltrack.identity.domain.vo.TokenHash;
import com.tribunaltrack.identity.infra.security.JwtProperties;
import com.tribunaltrack.shared.exception.AuthenticationException;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Token lifecycle service (Blueprint §6 Identity {@code TokenService}: token
 * issue + validate; §9 refresh rotation + revocation). Issues an access+refresh
 * pair, rotates the refresh token on exchange (revoking the presented one and
 * linking it to its successor), and revokes on logout.
 */
@Service
public class TokenService {

    private final AccessTokenService accessTokenService;
    private final RefreshTokenFactory refreshTokenFactory;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties;

    public TokenService(
            AccessTokenService accessTokenService,
            RefreshTokenFactory refreshTokenFactory,
            RefreshTokenRepository refreshTokenRepository,
            JwtProperties jwtProperties) {
        this.accessTokenService = accessTokenService;
        this.refreshTokenFactory = refreshTokenFactory;
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtProperties = jwtProperties;
    }

    /** Issues a fresh access+refresh pair for an authenticated user. */
    @Transactional
    public TokenPair issueFor(User user) {
        IssuedAccessToken access = accessTokenService.issue(user);
        RefreshTokenFactory.MintedRefreshToken minted = refreshTokenFactory.mint();

        Instant issuedAt = Instant.now();
        Instant refreshExpiresAt = issuedAt.plus(jwtProperties.refreshTokenTtl());
        refreshTokenRepository.save(
                RefreshToken.issue(user.id(), minted.hash(), issuedAt, refreshExpiresAt));

        return new TokenPair(
                access.value(), access.expiresAt(), minted.rawValue(), refreshExpiresAt);
    }

    /**
     * Rotates a presented refresh token: verifies it is active, revokes it,
     * links it to a new successor, and issues a new pair. Reuse of an already
     * revoked token triggers defence-in-depth revocation of all the user's
     * tokens.
     *
     * @throws AuthenticationException if the token is unknown, expired, or revoked
     */
    @Transactional
    public TokenPair rotate(String presentedRefreshToken, User user) {
        TokenHash presentedHash = refreshTokenFactory.hash(presentedRefreshToken);
        RefreshToken existing = refreshTokenRepository
                .findByTokenHash(presentedHash)
                .orElseThrow(() -> new AuthenticationException("Refresh token is invalid"));

        Instant now = Instant.now();
        if (existing.isRevoked()) {
            // Reuse of a rotated/revoked token — revoke the whole family.
            refreshTokenRepository.revokeAllForUser(existing.userId(), now);
            throw new AuthenticationException("Refresh token has been revoked");
        }
        if (!existing.isActive(now)) {
            throw new AuthenticationException("Refresh token has expired");
        }

        RefreshTokenFactory.MintedRefreshToken minted = refreshTokenFactory.mint();
        existing.rotateTo(minted.hash(), now);
        refreshTokenRepository.save(existing);

        Instant refreshExpiresAt = now.plus(jwtProperties.refreshTokenTtl());
        refreshTokenRepository.save(
                RefreshToken.issue(user.id(), minted.hash(), now, refreshExpiresAt));

        IssuedAccessToken access = accessTokenService.issue(user);
        return new TokenPair(
                access.value(), access.expiresAt(), minted.rawValue(), refreshExpiresAt);
    }

    /** Resolves the user id bound to a presented refresh token, if any. */
    @Transactional(readOnly = true)
    public Long resolveUserId(String presentedRefreshToken) {
        TokenHash hash = refreshTokenFactory.hash(presentedRefreshToken);
        return refreshTokenRepository
                .findByTokenHash(hash)
                .map(RefreshToken::userId)
                .orElseThrow(() -> new AuthenticationException("Refresh token is invalid"));
    }

    /** Revokes a single presented refresh token (logout). Idempotent. */
    @Transactional
    public void revoke(String presentedRefreshToken) {
        TokenHash hash = refreshTokenFactory.hash(presentedRefreshToken);
        refreshTokenRepository
                .findByTokenHash(hash)
                .ifPresent(token -> {
                    token.revoke(Instant.now());
                    refreshTokenRepository.save(token);
                });
    }

    /** Revokes every active refresh token for a user (logout-all / compromise). */
    @Transactional
    public int revokeAllForUser(Long userId) {
        return refreshTokenRepository.revokeAllForUser(userId, Instant.now());
    }
}
