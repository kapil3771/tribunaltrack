package com.tribunaltrack.desktop.auth;

import java.util.Set;

/**
 * Identity derived from the access-token claims. Mirrors the claims embedded by the
 * backend ({@code sub}, {@code uid}, {@code role}, {@code perms}).
 */
public record AuthenticatedUser(
        Long userId,
        String username,
        String role,
        Set<String> permissions) {

    public AuthenticatedUser {
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }

    public String displayRole() {
        return role == null ? "" : role.replace('_', ' ');
    }
}
