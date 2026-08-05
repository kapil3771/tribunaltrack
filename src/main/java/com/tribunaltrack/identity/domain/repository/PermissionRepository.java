package com.tribunaltrack.identity.domain.repository;

import com.tribunaltrack.identity.domain.model.Permission;
import com.tribunaltrack.identity.domain.vo.PermissionCode;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Repository port for the {@link Permission} aggregate (Blueprint §14).
 * Framework-free.
 */
public interface PermissionRepository {

    Permission save(Permission permission);

    Optional<Permission> findById(Long id);

    Optional<Permission> findByCode(PermissionCode code);

    boolean existsByCode(PermissionCode code);

    Set<Permission> findByCodes(Collection<PermissionCode> codes);

    List<Permission> findAll();

    void deleteById(Long id);
}
