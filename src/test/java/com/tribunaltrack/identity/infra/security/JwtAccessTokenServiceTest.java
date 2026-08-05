package com.tribunaltrack.identity.infra.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.identity.app.port.IssuedAccessToken;
import com.tribunaltrack.identity.domain.model.Permission;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.vo.HashedPassword;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.shared.exception.AuthenticationException;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

/**
 * Verifies the RS256 issue/verify round trip (Blueprint §9): a token signed with
 * the private key verifies with the public key, carries the expected claims, and
 * is rejected when expired, tampered, or signed under a different issuer. Uses
 * the checked-in test key pair under {@code classpath:keys/}; no Spring context.
 */
class JwtAccessTokenServiceTest {

    private static final String PRIVATE_KEY = "classpath:keys/test-private.pem";
    private static final String PUBLIC_KEY = "classpath:keys/test-public.pem";

    private final DefaultResourceLoader resourceLoader = new DefaultResourceLoader();

    private JwtAccessTokenService serviceWith(Duration accessTtl, String issuer) {
        JwtProperties properties = new JwtProperties(
                issuer, accessTtl, Duration.ofDays(7), PRIVATE_KEY, PUBLIC_KEY);
        RsaKeyProvider keys = new RsaKeyProvider(properties, resourceLoader);
        return new JwtAccessTokenService(keys, properties);
    }

    private static User userWithPermissions(String... codes) {
        Set<Permission> permissions = java.util.Arrays.stream(codes)
                .map(c -> Permission.rehydrate((long) c.hashCode(), PermissionCode.of(c), c))
                .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new));
        Role role = Role.rehydrate(7L, RoleName.of("TRIBUNAL_CLERK"), "Clerk", permissions);
        return User.rehydrate(
                42L,
                Username.of("j.clerk"),
                HashedPassword.ofHash("$2a$dummy"),
                "J. Clerk",
                "j.clerk@example.test",
                role,
                true,
                false,
                null);
    }

    @Test
    void issuesTokenThatVerifiesWithMatchingClaims() {
        JwtAccessTokenService service = serviceWith(Duration.ofMinutes(15), "tribunaltrack");
        User user = userWithPermissions("USER_READ", "USER_CREATE");

        IssuedAccessToken issued = service.issue(user);
        AuthenticatedPrincipal principal = service.verify(issued.value());

        assertThat(issued.value()).isNotBlank();
        assertThat(issued.expiresAt()).isAfter(issued.issuedAt());
        assertThat(principal.userId()).isEqualTo(42L);
        assertThat(principal.username()).isEqualTo("j.clerk");
        assertThat(principal.roleName()).isEqualTo("TRIBUNAL_CLERK");
        assertThat(principal.permissions()).containsExactlyInAnyOrder("USER_READ", "USER_CREATE");
    }

    @Test
    void rejectsExpiredToken() {
        JwtAccessTokenService service = serviceWith(Duration.ofSeconds(-1), "tribunaltrack");
        String token = service.issue(userWithPermissions("USER_READ")).value();

        assertThatThrownBy(() -> service.verify(token))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    void rejectsTamperedToken() {
        JwtAccessTokenService service = serviceWith(Duration.ofMinutes(15), "tribunaltrack");
        String token = service.issue(userWithPermissions("USER_READ")).value();
        // Flip a character in the payload segment to break the signature.
        String tampered = token.substring(0, token.length() - 4)
                + (token.endsWith("A") ? "B" : "A")
                + token.substring(token.length() - 3);

        assertThatThrownBy(() -> service.verify(tampered))
                .isInstanceOf(AuthenticationException.class);
    }

    @Test
    void rejectsTokenFromDifferentIssuer() {
        String token = serviceWith(Duration.ofMinutes(15), "someone-else")
                .issue(userWithPermissions("USER_READ"))
                .value();
        JwtAccessTokenService verifier = serviceWith(Duration.ofMinutes(15), "tribunaltrack");

        assertThatThrownBy(() -> verifier.verify(token))
                .isInstanceOf(AuthenticationException.class);
    }
}
