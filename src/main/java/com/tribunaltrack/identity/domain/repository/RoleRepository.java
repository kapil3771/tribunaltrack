package com.tribunaltrack.identity.domain.repository;

import com.tribunaltrack.identity.domain.model.Role;
import com.tribunaltrack.identity.domain.vo.RoleName;
import java.util.List;
import java.util.Optional;

/**
 * Repository port for the {@link Role} aggregate (Blueprint §14). Framework-free.
 */
public interface RoleRepository {

    Role save(Role role);

    Optional<Role> findById(Long id);

    Optional<Role> findByName(RoleName name);

    boolean existsByName(RoleName name);

    List<Role> findAll();

    void deleteById(Long id);
}
