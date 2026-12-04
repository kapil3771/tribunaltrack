package com.tribunaltrack.identity.infra.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link PermissionJpaEntity}. */
public interface PermissionJpaRepository extends JpaRepository<PermissionJpaEntity, Long> {

    Optional<PermissionJpaEntity> findByCode(String code);

    boolean existsByCode(String code);

    List<PermissionJpaEntity> findByCodeIn(Collection<String> codes);
}
