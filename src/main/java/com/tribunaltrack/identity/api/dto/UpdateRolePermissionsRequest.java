package com.tribunaltrack.identity.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Replaces a role's permission grants (Blueprint §7 Roles PUT). */
public record UpdateRolePermissionsRequest(
        @NotNull(message = "permissions is required") List<String> permissions) {
}
