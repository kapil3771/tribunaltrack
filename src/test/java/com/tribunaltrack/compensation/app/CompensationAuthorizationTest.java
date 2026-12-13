package com.tribunaltrack.compensation.app;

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

class CompensationAuthorizationTest {
    private final UserRepository users=mock(UserRepository.class);
    private final CompensationAuthorization authorization=new CompensationAuthorization(users);
    private Role role;
    private User user;
    @BeforeEach void fixture() {
        role=Role.create(RoleName.of("TRIBUNAL_CLERK"),"Synthetic role");
        role.grant(Permission.create(PermissionCode.of("AWARD_FINALIZE"),"Synthetic grant"));
        user=User.rehydrate(9L,Username.of("clerk"),HashedPassword.ofHash("synthetic-hash"),"Clerk","clerk@example.test",role,true,false,null);
        when(users.findById(9L)).thenReturn(Optional.of(user));
        TestPrincipals.authenticateAs(9L,"clerk","TRIBUNAL_CLERK","AWARD_FINALIZE");
    }
    @AfterEach void clear() { TestPrincipals.clear(); }
    @Test void legitimateCurrentClerkCanFinalize() { assertEquals(9L,authorization.requireTribunal("AWARD_FINALIZE").userId()); }
    @Test void disabledAccountIsDenied() { user.disable();assertThrows(AuthorizationException.class,()->authorization.requireTribunal("AWARD_FINALIZE")); }
    @Test void temporarilyLockedAccountIsDenied() { user.registerFailedLogin(1,Duration.ofMinutes(5),Instant.now());assertThrows(AuthorizationException.class,()->authorization.require("AWARD_FINALIZE")); }
    @Test void changedRoleIsDeniedDespiteOldToken() { user.assignRole(Role.create(RoleName.of("IO"),"Changed"));assertThrows(AuthorizationException.class,()->authorization.require("AWARD_FINALIZE")); }
    @Test void removedPermissionIsDeniedDespiteOldToken() { role.revoke(PermissionCode.of("AWARD_FINALIZE"));assertThrows(AuthorizationException.class,()->authorization.require("AWARD_FINALIZE")); }
    @Test void adminCannotBypassStatutoryFinalizerRole() {
        var admin=Role.create(RoleName.of("ADMIN"),"Admin");admin.grant(Permission.create(PermissionCode.of("AWARD_FINALIZE"),"Existing grant"));
        user.assignRole(admin);TestPrincipals.authenticateAs(9L,"clerk","ADMIN","AWARD_FINALIZE");
        assertThrows(AuthorizationException.class,()->authorization.requireTribunal("AWARD_FINALIZE"));
    }
    @Test void missingAccountOrPrincipalFailsClosed() {
        when(users.findById(9L)).thenReturn(Optional.empty());assertThrows(AuthorizationException.class,()->authorization.require("AWARD_FINALIZE"));
        TestPrincipals.clear();assertThrows(AuthorizationException.class,()->authorization.require("AWARD_FINALIZE"));
    }
}
