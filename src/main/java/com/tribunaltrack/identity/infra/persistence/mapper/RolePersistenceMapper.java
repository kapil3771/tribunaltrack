package com.tribunaltrack.identity.infra.persistence.mapper;

import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.identity.infra.persistence.PermissionJpaEntity;
import com.tribunaltrack.identity.infra.persistence.RoleJpaEntity;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Maps between the {@link Role} domain aggregate (with its permission set) and
 * its {@link RoleJpaEntity} row representation.
 */
public final class RolePersistenceMapper {

    private RolePersistenceMapper() {
    }

    public static Role toDomain(RoleJpaEntity entity) {
        Set<com.tribunaltrack.identity.domain.model.Permission> permissions =
                entity.getPermissions().stream()
                        .map(PermissionPersistenceMapper::toDomain)
                        .collect(Collectors.toCollection(LinkedHashSet::new));
        return Role.rehydrate(
                entity.getId(), RoleName.of(entity.getRoleName()), entity.getDescription(), permissions);
    }

    /**
     * Builds a new (unpersisted) entity graph from a domain role. Permission
     * members are attached as managed references supplied by the caller so the
     * junction is written without re-inserting permission rows.
     */
    public static RoleJpaEntity toNewEntity(Role role, Set<PermissionJpaEntity> managedPermissions) {
        RoleJpaEntity entity = new RoleJpaEntity(role.name().value(), role.description());
        entity.setPermissions(new LinkedHashSet<>(managedPermissions));
        return entity;
    }

    /** Copies mutable state from a domain role onto an already-managed entity. */
    public static void applyToEntity(
            Role role, RoleJpaEntity entity, Set<PermissionJpaEntity> managedPermissions) {
        entity.setDescription(role.description());
        entity.getPermissions().clear();
        entity.getPermissions().addAll(managedPermissions);
    }
}
