package com.tribunaltrack.identity.api;

import com.tribunaltrack.identity.api.dto.CreateRoleRequest;
import com.tribunaltrack.identity.api.dto.RoleResponse;
import com.tribunaltrack.identity.api.dto.UpdateRolePermissionsRequest;
import com.tribunaltrack.identity.app.PermissionService;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.domain.vo.RoleName;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Role endpoints (Blueprint §7 {@code Roles/Permissions: GET POST PUT DELETE}).
 * Reads require {@code ROLE_READ}; mutations require {@code ROLE_MANAGE}
 * (§9 RBAC). Controllers delegate to {@link PermissionService}.
 */
@RestController
@RequestMapping("/api/v1/roles")
public class RoleController {

    private final PermissionService permissionService;

    public RoleController(PermissionService permissionService) {
        this.permissionService = permissionService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_READ')")
    public List<RoleResponse> list() {
        return permissionService.listRoles().stream().map(RoleResponse::from).toList();
    }

    @GetMapping("/{name}")
    @PreAuthorize("hasAuthority('ROLE_READ')")
    public RoleResponse get(@PathVariable String name) {
        return RoleResponse.from(permissionService.getRole(RoleName.of(name)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public ResponseEntity<RoleResponse> create(@Valid @RequestBody CreateRoleRequest request) {
        RoleName name = RoleName.of(request.name());
        Role created = permissionService.createRole(name, request.description());
        if (request.permissions() != null && !request.permissions().isEmpty()) {
            created = permissionService.setRolePermissions(name, toCodes(request.permissions()));
        }
        return ResponseEntity.created(URI.create("/api/v1/roles/" + created.name().value()))
                .body(RoleResponse.from(created));
    }

    @PutMapping("/{name}/permissions")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public RoleResponse setPermissions(
            @PathVariable String name, @Valid @RequestBody UpdateRolePermissionsRequest request) {
        Role updated =
                permissionService.setRolePermissions(RoleName.of(name), toCodes(request.permissions()));
        return RoleResponse.from(updated);
    }

    @DeleteMapping("/{name}")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public ResponseEntity<Void> delete(@PathVariable String name) {
        permissionService.deleteRole(RoleName.of(name));
        return ResponseEntity.noContent().build();
    }

    private static Set<PermissionCode> toCodes(List<String> raw) {
        return raw.stream().map(PermissionCode::of).collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }
}
