package com.tribunaltrack.identity.infra.persistence.adapter;

import com.tribunaltrack.identity.domain.model.User;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.identity.infra.persistence.RoleJpaEntity;
import com.tribunaltrack.identity.infra.persistence.RoleJpaRepository;
import com.tribunaltrack.identity.infra.persistence.UserJpaEntity;
import com.tribunaltrack.identity.infra.persistence.UserJpaRepository;
import com.tribunaltrack.identity.infra.persistence.mapper.UserPersistenceMapper;
import com.tribunaltrack.shared.exception.IntegrityException;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/**
 * JPA adapter implementing the {@link UserRepository} domain port. The user's
 * role is resolved to an already-persisted {@link RoleJpaEntity} so the
 * {@code role_id} FK is written without duplicating the role row.
 */
@Repository
public class UserRepositoryAdapter implements UserRepository {

    private final UserJpaRepository jpa;
    private final RoleJpaRepository roleJpa;

    public UserRepositoryAdapter(UserJpaRepository jpa, RoleJpaRepository roleJpa) {
        this.jpa = jpa;
        this.roleJpa = roleJpa;
    }

    @Override
    public User save(User user) {
        RoleJpaEntity managedRole = roleJpa
                .findByRoleName(user.role().name().value())
                .orElseThrow(() -> new IntegrityException(
                        "Role " + user.role().name() + " is not persisted"));
        UserJpaEntity entity;
        if (user.id() == null) {
            entity = UserPersistenceMapper.toNewEntity(user, managedRole);
        } else {
            entity = jpa.findById(user.id())
                    .orElseGet(() -> UserPersistenceMapper.toNewEntity(user, managedRole));
            UserPersistenceMapper.applyToEntity(user, entity, managedRole);
        }
        return UserPersistenceMapper.toDomain(jpa.save(entity));
    }

    @Override
    public Optional<User> findById(Long id) {
        return jpa.findById(id).map(UserPersistenceMapper::toDomain);
    }

    @Override
    public Optional<User> findByUsername(Username username) {
        return jpa.findByUsername(username.value()).map(UserPersistenceMapper::toDomain);
    }

    @Override
    public boolean existsByUsername(Username username) {
        return jpa.existsByUsername(username.value());
    }

    @Override
    public List<User> findAll() {
        return jpa.findAll().stream().map(UserPersistenceMapper::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        jpa.deleteById(id);
    }
}
