package com.tribunaltrack.identity.app.port;

import java.util.Set;

/**
 * Verified principal decoded from an access token (Blueprint §9). Carries the
 * subject identity and granted authorities used to build the security context.
 *
 * @param userId      subject user id ({@code uid} claim)
 * @param username    subject username (JWT {@code sub})
 * @param roleName    assigned role name ({@code role} claim)
 * @param permissions granted permission codes ({@code perms} claim)
 */
public record AuthenticatedPrincipal(
        Long userId, String username, String roleName, Set<String> permissions) {
}
