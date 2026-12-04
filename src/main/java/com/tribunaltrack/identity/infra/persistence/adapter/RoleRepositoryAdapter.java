package com.tribunaltrack.identity.infra.persistence.adapter;

import com.tribunaltrack.identity.domain.model.Permission;
import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.repository.RoleRepository;
import com.tribunaltrack.identity.domain.vo.RoleName;
import com.tribunaltrack.identity.infra.persistence.PermissionJpaEntity;
import com.tribunaltrack.identity.infra.persistence.PermissionJpaRepository;
import com.tribunaltrack.identity.infra.persistence.RoleJpaEntity;
import com.tribunaltrack.identity.infra.persistence.RoleJpaRepository;
import com.tribunaltrack.identity.infra.persistence.mapper.RolePersistenceMapper;
import com.tribunaltrack.shared.exception.IntegrityException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Repository;

/**
 * JPA adapter implementing the {@link RoleRepository} domain port. Resolves the
 * role's {@link Permission} members to already-persisted permission rows so the
 * {@code role_permissions} junction is written without duplicating permissions.
 */
@Repository
public class RoleRepositoryAdapter implements RoleRepository {

    private final RoleJpaRepository jpa;
    private final PermissionJpaRepository permissionJpa;

    public RoleRepositoryAdapter(RoleJpaRepository jpa, PermissionJpaRepository permissionJpa) {
        this.jpa = jpa;
        this.permissionJpa = permissionJpa;
    }

    @Override
    public Role save(Role role) {
        Set<PermissionJpaEntity> managed = resolvePermissions(role.permissions());
        RoleJpaEntity entity;
        if (role.id() == null) {
            entity = RolePersistenceMapper.toNewEntity(role, managed);
        } else {
            entity = jpa.findById(role.id())
                    .orElseGet(() -> RolePersistenceMapper.toNewEntity(role, managed));
            RolePersistenceMapper.applyToEntity(role, entity, managed);
        }
        return RolePersistenceMapper.toDomain(jpa.save(entity));
    }

    private Set<PermissionJpaEntity> resolvePermissions(Set<Permission> permissions) {
        Set<PermissionJpaEntity> managed = new LinkedHashSet<>();
        for (Permission permission : permissions) {
            PermissionJpaEntity entity = permissionJpa
                    .findByCode(permission.code().value())
                    .orElseThrow(() -> new IntegrityException(
                            "Permission " + permission.code() + " is not persisted"));
            managed.add(entity);
        }
        return managed;
    }

    @Override
    public Optional<Role> findById(Long id) {
        return jpa.findById(id).map(RolePersistenceMapper::toDomain);
    }

    @Override
    public Optional<Role> findByName(RoleName name) {
        return jpa.findByRoleName(name.value()).map(RolePersistenceMapper::toDomain);
    }

    @Override
    public boolean existsByName(RoleName name) {
        return jpa.existsByRoleName(name.value());
    }

    @Override
    public List<Role> findAll() {
        return jpa.findAll().stream().map(RolePersistenceMapper::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        jpa.deleteById(id);
    }
}
