package com.tribunaltrack.identity.infra.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.tribunaltrack.identity.domain.model.RefreshToken;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.RefreshTokenRepository;
import com.tribunaltrack.identity.domain.repository.RoleRepository;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.service.PasswordHasher;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.identity.domain.vo.TokenHash;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.support.PostgresIntegrationTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifies the identity persistence adapters + mappers against a real PostgreSQL
 * instance under the Flyway-owned V2 schema (Blueprint §14). The unit tests use
 * in-memory repositories; this test confirms the JPA mappings, the seeded roles/
 * permissions, and the refresh-token lifecycle actually round-trip through the
 * database and satisfy its FK/UNIQUE/CHECK constraints.
 */
@Transactional
class IdentityPersistenceIT extends PostgresIntegrationTest {

    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private PasswordHasher passwordHasher;

    // A bulk @Modifying UPDATE (revokeAllForUser) writes straight to the database
    // and bypasses Hibernate's first-level cache. In production each call runs in
    // its own request-scoped transaction, so the staleness is never observed; in
    // this single-transaction test we must flush + clear before re-reading to see
    // the persisted state rather than a cached entity.
    @PersistenceContext private EntityManager entityManager;

    @Test
    void seededRolesAndPermissionsAreResolvable() {
        Role admin = roleRepository.findByName(RoleName.of("ADMIN")).orElseThrow();

        // ADMIN is seeded with every identity-management permission (V2 migration).
        Set<PermissionCode> codes = admin.permissionCodes();
        assertThat(codes)
                .contains(
                        PermissionCode.of("USER_CREATE"),
                        PermissionCode.of("USER_READ"),
                        PermissionCode.of("ROLE_MANAGE"),
                        PermissionCode.of("PERMISSION_READ"));

        // IO may receive permissions from later bounded contexts, but never
        // identity-administration authorities.
        Role io = roleRepository.findByName(RoleName.of("IO")).orElseThrow();
        assertThat(io.permissionCodes()).doesNotContain(
                PermissionCode.of("USER_CREATE"),
                PermissionCode.of("USER_READ"),
                PermissionCode.of("USER_UPDATE"),
                PermissionCode.of("USER_DELETE"),
                PermissionCode.of("ROLE_READ"),
                PermissionCode.of("ROLE_MANAGE"),
                PermissionCode.of("PERMISSION_READ"));
    }

    @Test
    void userRoundTripsThroughDatabase() {
        Role io = roleRepository.findByName(RoleName.of("IO")).orElseThrow();
        User user = User.provision(
                Username.of("persist.user"),
                passwordHasher.hash("a-strong-password"),
                "Persist User",
                "persist.user@example.test",
                io);

        User saved = userRepository.save(user);
        assertThat(saved.id()).isNotNull();

        User found = userRepository.findByUsername(Username.of("persist.user")).orElseThrow();
        assertThat(found.id()).isEqualTo(saved.id());
        assertThat(found.displayName()).isEqualTo("Persist User");
        assertThat(found.role().name()).isEqualTo(RoleName.of("IO"));
        assertThat(found.canAuthenticate()).isTrue();
        assertThat(passwordHasher.matches("a-strong-password", found.password())).isTrue();
        assertThat(userRepository.existsByUsername(Username.of("persist.user"))).isTrue();
    }

    @Test
    void refreshTokenRotationAndRevocationPersist() {
        User owner = userRepository.save(User.provision(
                Username.of("token.owner"),
                passwordHasher.hash("another-password"),
                "Token Owner",
                "token.owner@example.test",
                roleRepository.findByName(RoleName.of("IO")).orElseThrow()));

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        TokenHash originalHash = TokenHash.ofHash("a".repeat(64));
        TokenHash successorHash = TokenHash.ofHash("b".repeat(64));

        refreshTokenRepository.save(
                RefreshToken.issue(owner.id(), originalHash, now, now.plus(Duration.ofDays(7))));

        RefreshToken stored = refreshTokenRepository.findByTokenHash(originalHash).orElseThrow();
        assertThat(stored.isActive(now)).isTrue();

        // Rotate: revoke + link to successor, persist both.
        stored.rotateTo(successorHash, now);
        refreshTokenRepository.save(stored);
        refreshTokenRepository.save(
                RefreshToken.issue(owner.id(), successorHash, now, now.plus(Duration.ofDays(7))));

        RefreshToken revoked = refreshTokenRepository.findByTokenHash(originalHash).orElseThrow();
        assertThat(revoked.isRevoked()).isTrue();
        assertThat(revoked.replacedByTokenHash()).isEqualTo(successorHash);

        // Revoke-all clears the still-active successor.
        int revokedCount = refreshTokenRepository.revokeAllForUser(owner.id(), now);
        assertThat(revokedCount).isEqualTo(1);

        // The bulk UPDATE bypassed the persistence context — flush any pending
        // work and clear it so the re-read reflects the database, mirroring a
        // fresh request.
        entityManager.flush();
        entityManager.clear();
        assertThat(refreshTokenRepository.findByTokenHash(successorHash).orElseThrow().isRevoked())
                .isTrue();
    }

    @Test
    void findByUnknownUsernameReturnsEmpty() {
        Optional<User> found = userRepository.findByUsername(Username.of("does.not.exist"));
        assertThat(found).isEmpty();
    }
}
