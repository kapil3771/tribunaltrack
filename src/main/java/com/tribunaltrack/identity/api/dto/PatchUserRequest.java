package com.tribunaltrack.identity.api.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Partial user-status/role update (Blueprint §7 Users PATCH). Any subset of the
 * fields may be supplied; null fields are left unchanged.
 */
public record PatchUserRequest(Boolean enabled, Boolean locked, String role) {
}
