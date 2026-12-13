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
import org.junit.jupiter.api.BeforeEach;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import static org.mockito.Mockito.*;
import java.util.Optional;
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
    private final UserRepository users = mock(UserRepository.class);

    @BeforeEach
    void storedAccount() {
        when(users.findById(42L)).thenReturn(Optional.of(userWithPermissions("USER_READ", "USER_CREATE")));
    }

    private JwtAccessTokenService serviceWith(Duration accessTtl, String issuer) {
        JwtProperties properties = new JwtProperties(
                issuer, accessTtl, Duration.ofDays(7), PRIVATE_KEY, PUBLIC_KEY);
        RsaKeyProvider keys = new RsaKeyProvider(properties, resourceLoader);
        return new JwtAccessTokenService(keys, properties, users);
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
    void existingTokenUsesCurrentRoleAndPermissions() {
        var service = serviceWith(Duration.ofMinutes(15), "tribunaltrack");
        var user = userWithPermissions("USER_READ", "USER_CREATE");
        String token = service.issue(user).value();
        user.assignRole(Role.rehydrate(8L, RoleName.of("OWNER"), "Owner", Set.of()));
        when(users.findById(42L)).thenReturn(Optional.of(user));
        assertThat(service.verify(token).roleName()).isEqualTo("OWNER");
        assertThat(service.verify(token).permissions()).isEmpty();
        user.disable();
        assertThatThrownBy(() -> service.verify(token)).isInstanceOf(AuthenticationException.class);
        when(users.findById(42L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.verify(token)).isInstanceOf(AuthenticationException.class);
    }

    @Test
    void rejectsTamperedToken() {
        JwtAccessTokenService service = serviceWith(Duration.ofMinutes(15), "tribunaltrack");
        String token = service.issue(userWithPermissions("USER_READ")).value();
        // Change an actual signature byte; comparing the final character could
        // leave the selected character unchanged and intermittently test a valid token.
        int position = token.lastIndexOf('.') + 5;
        char replacement = token.charAt(position) == 'A' ? 'B' : 'A';
        String tampered = token.substring(0, position) + replacement + token.substring(position + 1);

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
