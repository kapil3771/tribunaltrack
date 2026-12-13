package com.tribunaltrack.identity.infra.bootstrap;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.vo.Username;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Fail-safe tests for the development-only initial-user bootstrap (Patch A).
 * Verifies that no account is ever created without explicit enablement and
 * environment-provided credentials, and that the existing {@link UserAdminService}
 * provisioning path is reused when it does run.
 */
class InitialUserProvisionerTest {

    private final UserAdminService userAdminService = mock(UserAdminService.class);

    @Test
    void disabledBootstrapCreatesNoUser() {
        var provisioner = new InitialUserProvisioner(
                userAdminService,
                new InitialUserBootstrapProperties(
                        false, "ops.admin", "s3cret", "ADMIN", "Ops Admin", "ops@example.test"));

        provisioner.provisionIfConfigured();

        verifyNoInteractions(userAdminService);
    }

    @Test
    void enabledButMissingCredentialsCreatesNoUser() {
        var provisioner = new InitialUserProvisioner(
                userAdminService,
                new InitialUserBootstrapProperties(true, "", "   ", "ADMIN", null, null));

        provisioner.provisionIfConfigured();

        verifyNoInteractions(userAdminService);
    }

    @Test
    void existingUserIsNotRecreated() {
        User existing = mock(User.class);
        when(existing.username()).thenReturn(Username.of("ops.admin"));
        when(userAdminService.listUsers()).thenReturn(List.of(existing));

        var provisioner = new InitialUserProvisioner(
                userAdminService,
                new InitialUserBootstrapProperties(
                        true, "ops.admin", "s3cret", "ADMIN", "Ops Admin", "ops@example.test"));

        provisioner.provisionIfConfigured();

        verify(userAdminService, never())
                .provision(
                        org.mockito.ArgumentMatchers.anyString(),
                        org.mockito.ArgumentMatchers.anyString(),
                        org.mockito.ArgumentMatchers.any(),
                        org.mockito.ArgumentMatchers.any(),
                        org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void provisionsConfiguredAdminThroughExistingService() {
        when(userAdminService.listUsers()).thenReturn(List.of());

        var provisioner = new InitialUserProvisioner(
                userAdminService,
                new InitialUserBootstrapProperties(
                        true, " ops.admin ", "s3cret", "ADMIN", "Ops Admin", "ops@example.test"));

        provisioner.provisionIfConfigured();

        verify(userAdminService)
                .provision("ops.admin", "s3cret", "Ops Admin", "ops@example.test", "ADMIN");
    }

    @Test
    void roleDefaultsToAdminWhenUnset() {
        var properties = new InitialUserBootstrapProperties(
                true, "ops.admin", "s3cret", null, null, null);

        org.assertj.core.api.Assertions.assertThat(properties.role()).isEqualTo("ADMIN");
    }
}
