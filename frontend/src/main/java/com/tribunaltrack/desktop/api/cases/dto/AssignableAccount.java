package com.tribunaltrack.desktop.api.cases.dto;

/** Minimal staff-only choice for assigning an existing account. */
public record AssignableAccount(Long userId, String username, String displayName, String role) {
    @Override
    public String toString() {
        return username + (displayName == null || displayName.equals(username) ? "" : " — " + displayName);
    }
}
