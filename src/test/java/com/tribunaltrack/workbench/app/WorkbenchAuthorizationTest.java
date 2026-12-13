package com.tribunaltrack.workbench.app;

import com.tribunaltrack.identity.domain.model.*;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.*;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.support.TestPrincipals;
import java.time.*;
import java.util.Optional;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WorkbenchAuthorizationTest {
    private final UserRepository users = mock(UserRepository.class);
    private final WorkbenchAuthorization authorization = new WorkbenchAuthorization(users);
    private Role role;
    private User user;
    @BeforeEach void fixture() {
        role = Role.create(RoleName.of("IO"), "Synthetic role");
        role.grant(Permission.create(PermissionCode.of("CASE_READ"), "Read"));
        user = User.rehydrate(9L, Username.of("r3io"), HashedPassword.ofHash("synthetic-only"), "Synthetic IO", null, role, true, false, null);
        when(users.findById(9L)).thenReturn(Optional.of(user));
        TestPrincipals.authenticateAs(9L, "r3io", "IO", "CASE_READ", "AWARD_FINALIZE");
    }
    @AfterEach void clear() { TestPrincipals.clear(); }
    @Test void reloadsGrantsRatherThanTrustingTokenPermissions() {
        assertTrue(authorization.current().has("CASE_READ"));
        assertFalse(authorization.current().has("AWARD_FINALIZE"));
    }
    @Test void revokedPermissionDisappearsFromProjectionAccess() {
        role.revoke(PermissionCode.of("CASE_READ"));
        assertThrows(AuthorizationException.class, () -> authorization.current().require("CASE_READ"));
    }
    @Test void disabledAccountFailsClosed() { user.disable(); assertThrows(AuthorizationException.class, authorization::current); }
    @Test void lockedAccountFailsClosed() { user.lock(); assertThrows(AuthorizationException.class, authorization::current); }
    @Test void temporaryLockoutFailsClosed() { user.registerFailedLogin(1, Duration.ofMinutes(2), Instant.now()); assertThrows(AuthorizationException.class, authorization::current); }
    @Test void roleChangeCannotReuseOldPrincipal() { user.assignRole(Role.create(RoleName.of("ADMIN"), "Changed")); assertThrows(AuthorizationException.class, authorization::current); }
    @Test void missingAccountAndAnonymousPrincipalFailClosed() {
        when(users.findById(9L)).thenReturn(Optional.empty()); assertThrows(AuthorizationException.class, authorization::current);
        TestPrincipals.clear(); assertThrows(AuthorizationException.class, authorization::current);
    }
    @Test void mismatchedAccountIdentityFailsClosed() {
        TestPrincipals.authenticateAs(9L, "different", "IO", "CASE_READ");
        assertThrows(AuthorizationException.class, authorization::current);
    }
}
