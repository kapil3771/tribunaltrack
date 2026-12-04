package com.tribunaltrack.identity.api;

import com.tribunaltrack.identity.api.dto.PermissionResponse;
import com.tribunaltrack.identity.app.PermissionService;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Permission catalogue endpoint (Blueprint §7 {@code Permissions: GET}).
 * Permissions are seeded reference data (§9 roles-as-data); reads require the
 * {@code PERMISSION_READ} authority.
 */
@RestController
@RequestMapping("/api/v1/permissions")
public class PermissionController {

    private final PermissionService permissionService;

    public PermissionController(PermissionService permissionService) {
        this.permissionService = permissionService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISSION_READ')")
    public List<PermissionResponse> list() {
        return permissionService.listPermissions().stream().map(PermissionResponse::from).toList();
    }
}
