package com.tribunaltrack.identity.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tribunaltrack.identity.app.port.AccessTokenService;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.identity.app.port.IssuedAccessToken;
import com.tribunaltrack.identity.domain.model.Permission;
import com.tribunaltrack.identity.domain.model.RefreshToken;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.RefreshTokenRepository;
import com.tribunaltrack.identity.domain.vo.HashedPassword;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.identity.domain.vo.TokenHash;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.identity.infra.security.JwtProperties;
import com.tribunaltrack.identity.infra.security.Sha256RefreshTokenFactory;
import com.tribunaltrack.shared.exception.AuthenticationException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Verifies refresh-token rotation and reuse detection (Blueprint §9). On a valid
 * exchange the presented token is revoked and a distinct successor is issued; a
 * replayed (already-revoked) token triggers family-wide revocation; expired and
 * unknown tokens are rejected. Uses a real {@link Sha256RefreshTokenFactory}, an
 * in-memory repository, and a stub {@link AccessTokenService} — no Spring, no DB.
 */
class TokenServiceTest {

    private final Sha256RefreshTokenFactory refreshTokenFactory = new Sha256RefreshTokenFactory();
    private final InMemoryRefreshTokenRepository repository = new InMemoryRefreshTokenRepository();
    private final JwtProperties properties =
            new JwtProperties("tribunaltrack", Duration.ofMinutes(15), Duration.ofDays(7), "x", "y");
    private final TokenService tokenService = new TokenService(
            new StubAccessTokenService(), refreshTokenFactory, repository, properties);

    private static User user() {
        Permission read = Permission.rehydrate(1L, PermissionCode.of("USER_READ"), "read");
        Role role = Role.rehydrate(2L, RoleName.of("IO"), "IO", java.util.Set.of(read));
        return User.rehydrate(
                99L,
                Username.of("io.user"),
                HashedPassword.ofHash("$2a$dummy"),
                "IO User",
                "io@example.test",
                role,
                true,
                false,
                null);
    }

    @Test
    void issueForPersistsRefreshTokenAndReturnsPair() {
        TokenPair pair = tokenService.issueFor(user());

        assertThat(pair.accessToken()).isEqualTo("access-for-io.user");
        assertThat(pair.refreshToken()).isNotBlank();
        assertThat(repository.stored).hasSize(1);
        // Stored value is the hash, never the raw secret returned to the client.
        assertThat(repository.stored.get(0).tokenHash())
                .isEqualTo(refreshTokenFactory.hash(pair.refreshToken()));
    }

    @Test
    void rotateRevokesPresentedTokenAndIssuesDistinctSuccessor() {
        User user = user();
        String firstRefresh = tokenService.issueFor(user).refreshToken();

        TokenPair rotated = tokenService.rotate(firstRefresh, user);

        assertThat(rotated.refreshToken()).isNotEqualTo(firstRefresh);
        RefreshToken old = repository.findByTokenHash(refreshTokenFactory.hash(firstRefresh)).orElseThrow();
        assertThat(old.isRevoked()).isTrue();
        assertThat(old.replacedByTokenHash())
                .isEqualTo(refreshTokenFactory.hash(rotated.refreshToken()));
        // The successor is active and exchangeable.
        RefreshToken successor =
                repository.findByTokenHash(refreshTokenFactory.hash(rotated.refreshToken())).orElseThrow();
        assertThat(successor.isActive(Instant.now())).isTrue();
    }

    @Test
    void reuseOfRevokedTokenRevokesWholeFamily() {
        User user = user();
        String firstRefresh = tokenService.issueFor(user).refreshToken();
        tokenService.rotate(firstRefresh, user); // firstRefresh now revoked

        assertThatThrownBy(() -> tokenService.rotate(firstRefresh, user))
                .isInstanceOf(AuthenticationException.class);
        // Reuse detection revokes every token belonging to the user.
        assertThat(repository.stored).allMatch(RefreshToken::isRevoked);
    }

    @Test
    void rotateRejectsExpiredToken() {
        User user = user();
        Instant past = Instant.now().minus(Duration.ofDays(30));
        var minted = refreshTokenFactory.mint();
        repository.save(RefreshToken.issue(
                user.id(), minted.hash(), past, past.plus(Duration.ofMinutes(1))));

        assertThatThrownBy(() -> tokenService.rotate(minted.rawValue(), user))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    void rotateRejectsUnknownToken() {
        assertThatThrownBy(() -> tokenService.rotate("never-issued", user()))
                .isInstanceOf(AuthenticationException.class);
    }

    /** Stub that echoes a deterministic access token so assertions stay key-free. */
    private static final class StubAccessTokenService implements AccessTokenService {
        @Override
        public IssuedAccessToken issue(User user) {
            Instant now = Instant.now();
            return new IssuedAccessToken(
                    "access-for-" + user.username().value(), now, now.plus(Duration.ofMinutes(15)));
        }

        @Override
        public AuthenticatedPrincipal verify(String compactToken) {
            throw new UnsupportedOperationException("not used");
        }
    }

    /** Minimal in-memory {@link RefreshTokenRepository} keyed by token hash. */
    private static final class InMemoryRefreshTokenRepository implements RefreshTokenRepository {
        private final List<RefreshToken> stored = new ArrayList<>();

        @Override
        public RefreshToken save(RefreshToken token) {
            stored.removeIf(t -> t.tokenHash().equals(token.tokenHash()));
            stored.add(token);
            return token;
        }

        @Override
        public Optional<RefreshToken> findByTokenHash(TokenHash tokenHash) {
            return stored.stream().filter(t -> t.tokenHash().equals(tokenHash)).findFirst();
        }

        @Override
        public int revokeAllForUser(Long userId, Instant when) {
            int count = 0;
            for (RefreshToken token : stored) {
                if (token.userId().equals(userId) && !token.isRevoked()) {
                    token.revoke(when);
                    count++;
                }
            }
            return count;
        }

        @Override
        public int deleteExpired(Instant cutoff) {
            return 0;
        }
    }
}
