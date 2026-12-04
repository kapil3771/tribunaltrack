package com.tribunaltrack.identity.infra.bootstrap;

import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Development-only bootstrap that provisions a single initial user (normally an
 * ADMIN) so a fresh database has an account able to authenticate and provision
 * the rest. It reuses the existing {@link UserAdminService} path — BCrypt
 * hashing, role resolution, uniqueness and the {@code UserProvisionedEvent} —
 * rather than introducing a parallel mechanism.
 *
 * <p>Safety properties: the component only exists under the {@code dev} profile,
 * and even then does nothing unless {@code enabled} is true and both username
 * and password are provided. When configuration is missing it logs a warning
 * and creates no account, so there is never a default/blank administrator.
 */
@Component
@Profile("dev")
public class InitialUserProvisioner {

    private static final Logger log = LoggerFactory.getLogger(InitialUserProvisioner.class);

    private final UserAdminService userAdminService;
    private final InitialUserBootstrapProperties properties;

    public InitialUserProvisioner(
            UserAdminService userAdminService, InitialUserBootstrapProperties properties) {
        this.userAdminService = userAdminService;
        this.properties = properties;
    }

    /** Provisions the configured initial user if safe and necessary; never throws on missing config. */
    public void provisionIfConfigured() {
        if (!properties.enabled()) {
            log.info("Initial-user bootstrap is disabled; no account created.");
            return;
        }
        String username = trimmed(properties.username());
        String password = properties.password();
        if (username == null || password == null || password.isBlank()) {
            log.warn(
                    "Initial-user bootstrap is enabled but BOOTSTRAP_INITIAL_USER_USERNAME and/or "
                            + "BOOTSTRAP_INITIAL_USER_PASSWORD are missing; skipping. "
                            + "No default administrator was created.");
            return;
        }
        boolean exists = userAdminService.listUsers().stream()
                .map(User::username)
                .anyMatch(name -> name.value().equals(username));
        if (exists) {
            log.info("Initial user '{}' already exists; skipping provisioning.", username);
            return;
        }
        userAdminService.provision(
                username,
                password,
                blankToNull(properties.displayName()),
                blankToNull(properties.email()),
                properties.role());
        log.info(
                "Provisioned initial user '{}' with role '{}' from environment configuration.",
                username,
                properties.role());
    }

    private static String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
