package com.tribunaltrack.identity.domain.model;

import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Role aggregate (Blueprint §2 Identity owns {@code Role}; §4 {@code roles}
 * table + M:N {@code role_permissions}; §9 RBAC roles-as-data).
 *
 * <p>Holds its granted {@link Permission} set. Mutations go through
 * {@link #grant}/{@link #revoke} so the invariant (no null members) is enforced
 * inside the aggregate boundary. Framework-free.
 */
public final class Role {

    private final Long id;
    private final RoleName name;
    private String description;
    private final Set<Permission> permissions;

    private Role(Long id, RoleName name, String description, Set<Permission> permissions) {
        this.name = Objects.requireNonNull(name, "name");
        this.id = id;
        this.description = description;
        this.permissions = new LinkedHashSet<>(permissions);
    }

    /** Reconstitutes a persisted role with its permission set. */
    public static Role rehydrate(
            Long id, RoleName name, String description, Set<Permission> permissions) {
        if (id == null) {
            throw new ValidationException("Persisted role requires an id");
        }
        return new Role(id, name, description, permissions == null ? Set.of() : permissions);
    }

    /** Creates a new, not-yet-persisted role. */
    public static Role create(RoleName name, String description) {
        return new Role(null, name, description, Set.of());
    }

    /** Grants a permission; idempotent. */
    public void grant(Permission permission) {
        permissions.add(Objects.requireNonNull(permission, "permission"));
    }

    /** Revokes a permission; no-op if not held. */
    public void revoke(PermissionCode code) {
        permissions.removeIf(p -> p.code().equals(code));
    }

    /** Replaces the entire permission set. */
    public void replacePermissions(Set<Permission> replacement) {
        permissions.clear();
        if (replacement != null) {
            replacement.forEach(this::grant);
        }
    }

    public boolean hasPermission(PermissionCode code) {
        return permissions.stream().anyMatch(p -> p.code().equals(code));
    }

    public void rename(String description) {
        this.description = description;
    }

    public Long id() {
        return id;
    }

    public RoleName name() {
        return name;
    }

    public String description() {
        return description;
    }

    /** Unmodifiable view of granted permissions. */
    public Set<Permission> permissions() {
        return Collections.unmodifiableSet(permissions);
    }

    /** Permission codes held by this role. */
    public Set<PermissionCode> permissionCodes() {
        return permissions.stream().map(Permission::code).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Role that && name.equals(that.name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        return "Role[" + name + "]";
    }
}
