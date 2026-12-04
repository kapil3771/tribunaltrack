package com.tribunaltrack.identity.api.dto;

import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import java.util.List;

/** Role projection with its granted permission codes. */
public record RoleResponse(Long id, String name, String description, List<String> permissions) {

    public static RoleResponse from(Role role) {
        List<String> codes = role.permissionCodes().stream()
                .map(PermissionCode::value)
                .sorted()
                .toList();
        return new RoleResponse(role.id(), role.name().value(), role.description(), codes);
    }
}
