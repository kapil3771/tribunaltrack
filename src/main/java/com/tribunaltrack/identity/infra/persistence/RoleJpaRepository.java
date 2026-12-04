package com.tribunaltrack.identity.infra.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link RoleJpaEntity}. */
public interface RoleJpaRepository extends JpaRepository<RoleJpaEntity, Long> {

    Optional<RoleJpaEntity> findByRoleName(String roleName);

    boolean existsByRoleName(String roleName);
}
