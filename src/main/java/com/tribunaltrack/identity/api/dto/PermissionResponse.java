package com.tribunaltrack.identity.api.dto;

import com.tribunaltrack.identity.domain.model.Permission;

/** Permission projection. */
public record PermissionResponse(Long id, String code, String description) {

    public static PermissionResponse from(Permission permission) {
        return new PermissionResponse(
                permission.id(), permission.code().value(), permission.description());
    }
}
