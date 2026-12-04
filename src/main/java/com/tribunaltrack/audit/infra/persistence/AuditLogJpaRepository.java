package com.tribunaltrack.audit.infra.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface AuditLogJpaRepository
        extends JpaRepository<AuditLogJpaEntity, UUID>, JpaSpecificationExecutor<AuditLogJpaEntity> {

    Optional<AuditLogJpaEntity> findTopByOrderByTimestampDesc();

    List<AuditLogJpaEntity> findAllByOrderByTimestampAsc();
}
