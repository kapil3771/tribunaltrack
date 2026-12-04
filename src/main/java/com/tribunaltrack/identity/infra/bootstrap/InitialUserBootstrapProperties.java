package com.tribunaltrack.identity.infra.bootstrap;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for the development-only initial-user bootstrap (Blueprint §7
 * Auth / §9 RBAC). Every value is supplied from the environment
 * ({@code BOOTSTRAP_INITIAL_USER_*}); no credentials are ever defaulted in
 * source. The bootstrap is additionally gated behind the {@code dev} Spring
 * profile and the {@link #enabled()} flag, which defaults to {@code false}, so
 * a production deployment (default profile) can never create an administrator.
 *
 * @param enabled     whether the bootstrap may run at all (default {@code false})
 * @param username    username for the initial user; blank means "do not create"
 * @param password    raw password for the initial user; blank means "do not create"
 * @param role        role name for the initial user (default {@code ADMIN})
 * @param displayName optional display name
 * @param email       optional email
 */
@ConfigurationProperties(prefix = "app.bootstrap.initial-user")
public record InitialUserBootstrapProperties(
        boolean enabled,
        String username,
        String password,
        String role,
        String displayName,
        String email) {

    public InitialUserBootstrapProperties {
        role = (role == null || role.isBlank()) ? "ADMIN" : role.trim();
    }
}
