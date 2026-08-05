package com.tribunaltrack.identity.infra.persistence.adapter;

import com.tribunaltrack.identity.domain.model.Permission;
import com.tribunaltrack.identity.domain.repository.PermissionRepository;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import com.tribunaltrack.identity.infra.persistence.PermissionJpaEntity;
import com.tribunaltrack.identity.infra.persistence.PermissionJpaRepository;
import com.tribunaltrack.identity.infra.persistence.mapper.PermissionPersistenceMapper;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

/**
 * JPA adapter implementing the {@link PermissionRepository} domain port
 * (Blueprint §14: adapter in infra, port in domain).
 */
@Repository
public class PermissionRepositoryAdapter implements PermissionRepository {

    private final PermissionJpaRepository jpa;

    public PermissionRepositoryAdapter(PermissionJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Permission save(Permission permission) {
        PermissionJpaEntity saved = jpa.save(PermissionPersistenceMapper.toNewEntity(permission));
        return PermissionPersistenceMapper.toDomain(saved);
    }

    @Override
    public Optional<Permission> findById(Long id) {
        return jpa.findById(id).map(PermissionPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Permission> findByCode(PermissionCode code) {
        return jpa.findByCode(code.value()).map(PermissionPersistenceMapper::toDomain);
    }

    @Override
    public boolean existsByCode(PermissionCode code) {
        return jpa.existsByCode(code.value());
    }

    @Override
    public Set<Permission> findByCodes(Collection<PermissionCode> codes) {
        List<String> raw = codes.stream().map(PermissionCode::value).toList();
        return jpa.findByCodeIn(raw).stream()
                .map(PermissionPersistenceMapper::toDomain)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    @Override
    public List<Permission> findAll() {
        return jpa.findAll().stream().map(PermissionPersistenceMapper::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        jpa.deleteById(id);
    }
}
