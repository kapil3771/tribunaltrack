package com.tribunaltrack.identity.infra.persistence.mapper;

import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.vo.HashedPassword;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.identity.infra.persistence.RoleJpaEntity;
import com.tribunaltrack.identity.infra.persistence.UserJpaEntity;

/**
 * Maps between the {@link User} domain aggregate and its {@link UserJpaEntity}
 * row representation. The role is supplied as an already-managed
 * {@link RoleJpaEntity} so the FK is written without re-inserting the role.
 */
public final class UserPersistenceMapper {

    private UserPersistenceMapper() {
    }

    public static User toDomain(UserJpaEntity entity) {
        return User.rehydrate(
                entity.getId(),
                Username.of(entity.getUsername()),
                HashedPassword.ofHash(entity.getPasswordHash()),
                entity.getDisplayName(),
                entity.getEmail(),
                RolePersistenceMapper.toDomain(entity.getRole()),
                entity.isEnabled(),
                entity.isLocked(),
                entity.getLastLoginAt(),
                entity.getFailedLoginAttempts(),
                entity.getLockedUntil());
    }

    public static UserJpaEntity toNewEntity(User user, RoleJpaEntity managedRole) {
        UserJpaEntity entity = new UserJpaEntity();
        applyToEntity(user, entity, managedRole);
        return entity;
    }

    /** Copies mutable state from a domain user onto an already-managed entity. */
    public static void applyToEntity(User user, UserJpaEntity entity, RoleJpaEntity managedRole) {
        entity.setUsername(user.username().value());
        entity.setPasswordHash(user.password().value());
        entity.setDisplayName(user.displayName());
        entity.setEmail(user.email());
        entity.setRole(managedRole);
        entity.setEnabled(user.isEnabled());
        entity.setLocked(user.isLocked());
        entity.setLastLoginAt(user.lastLoginAt());
        entity.setFailedLoginAttempts(user.failedLoginAttempts());
        entity.setLockedUntil(user.lockedUntil());
    }
}
