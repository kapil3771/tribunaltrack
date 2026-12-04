package com.tribunaltrack.notification.infra.persistence;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface NotificationEventJpaRepository extends JpaRepository<NotificationEventJpaEntity, Long> {

    List<NotificationEventJpaEntity> findByCaseIdOrderByIdAsc(Long caseId);

    @Query("select e from NotificationEventJpaEntity e "
            + "where e.status = 'FAILED' and e.nextAttemptAt is not null "
            + "and e.nextAttemptAt <= :now order by e.nextAttemptAt asc")
    List<NotificationEventJpaEntity> findDue(@Param("now") Instant now, Pageable pageable);
}
