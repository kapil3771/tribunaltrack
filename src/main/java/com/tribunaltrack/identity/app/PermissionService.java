package com.tribunaltrack.identity.app;

import com.tribunaltrack.identity.domain.model.Permission;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.repository.PermissionRepository;
import com.tribunaltrack.identity.domain.repository.RoleRepository;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * RBAC read/resolution and role administration (Blueprint §6 Identity
 * {@code PermissionService}: RBAC resolution; §9 roles-as-data). Roles and
 * permissions are seeded as data (V2 migration); this service reads them and
 * manages a role's permission grants.
 */
@Service
public class PermissionService {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;

    public PermissionService(
            RoleRepository roleRepository, PermissionRepository permissionRepository) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
    }

    @Transactional(readOnly = true)
    public List<Role> listRoles() {
        return roleRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Role getRole(RoleName name) {
        return roleRepository
                .findByName(name)
                .orElseThrow(() -> ResourceNotFoundException.of("Role", name));
    }

    @Transactional(readOnly = true)
    public List<Permission> listPermissions() {
        return permissionRepository.findAll();
    }

    /** Effective permission codes for a role (RBAC resolution). */
    @Transactional(readOnly = true)
    public Set<PermissionCode> resolvePermissions(RoleName roleName) {
        return getRole(roleName).permissionCodes();
    }

    /** Creates a new role (permissions granted separately). */
    @Transactional
    public Role createRole(RoleName name, String description) {
        if (roleRepository.existsByName(name)) {
            throw new ValidationException("Role " + name + " already exists");
        }
        return roleRepository.save(Role.create(name, description));
    }

    /** Replaces a role's permission grants with the given codes. */
    @Transactional
    public Role setRolePermissions(RoleName name, Set<PermissionCode> codes) {
        Role role = getRole(name);
        Set<Permission> resolved = permissionRepository.findByCodes(codes);
        if (resolved.size() != codes.size()) {
            Set<PermissionCode> found =
                    resolved.stream().map(Permission::code).collect(Collectors.toSet());
            Set<PermissionCode> missing = codes.stream()
                    .filter(c -> !found.contains(c))
                    .collect(Collectors.toSet());
            throw new ValidationException("Unknown permission codes: " + missing);
        }
        role.replacePermissions(resolved);
        return roleRepository.save(role);
    }

    /** Deletes a role by name. */
    @Transactional
    public void deleteRole(RoleName name) {
        Role role = getRole(name);
        roleRepository.deleteById(role.id());
    }
}
