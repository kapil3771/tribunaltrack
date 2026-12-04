package com.tribunaltrack.identity.api.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

/** Role creation payload (Blueprint §7 Roles POST). */
public record CreateRoleRequest(
        @NotBlank(message = "name is required") String name,
        String description,
        List<String> permissions) {
}
