package com.tribunaltrack.identity.infra.persistence.mapper;

import com.tribunaltrack.identity.domain.model.Permission;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.infra.persistence.PermissionJpaEntity;

/**
 * Maps between the {@link Permission} domain aggregate and its
 * {@link PermissionJpaEntity} row representation. Hand-written (not MapStruct)
 * because the domain uses static factories and value objects rather than
 * setters/getters MapStruct can reflect over.
 */
public final class PermissionPersistenceMapper {

    private PermissionPersistenceMapper() {
    }

    public static Permission toDomain(PermissionJpaEntity entity) {
        return Permission.rehydrate(
                entity.getId(), PermissionCode.of(entity.getCode()), entity.getDescription());
    }

    public static PermissionJpaEntity toNewEntity(Permission permission) {
        return new PermissionJpaEntity(permission.code().value(), permission.description());
    }
}
