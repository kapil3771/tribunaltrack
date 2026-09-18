package com.tribunaltrack.audit.infra.persistence;

import com.tribunaltrack.audit.app.AuditHashChain;
import com.tribunaltrack.audit.domain.model.AuditLog;
import com.tribunaltrack.audit.domain.repository.AuditLogRepository;
import com.tribunaltrack.audit.domain.repository.AuditSearchCriteria;
import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import com.tribunaltrack.audit.domain.vo.AuditSubject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * JDBC/JPA adapter for the append-only audit trail.
 *
 * <p><strong>Chain serialization.</strong> A global PostgreSQL advisory
 * transaction lock ({@code pg_advisory_xact_lock}) is taken before reading the
 * chain head and is released when the transaction commits. Two concurrent
 * writers — including writers in different application instances — therefore
 * cannot claim the same previous hash. An in-memory lock would not survive
 * multiple instances, which is why the lock lives in the database.
 *
 * <p>The stored timestamp is kept strictly increasing under that lock so the
 * chain has a deterministic order even when two appends would otherwise share
 * an identical {@code Instant}; the chain head is always the greatest timestamp.
 *
 * <p>WORM protection itself is enforced by the {@code audit_logs} trigger in
 * {@code V9__audit.sql}: Hibernate never issues UPDATE or DELETE here, and the
 * database rejects it if anything tries.
 */
@Repository
public class AuditPersistenceAdapter implements AuditLogRepository {

    /** Stable lock key for the single global audit chain (Sprint 10 decision 2). */
    private static final long CHAIN_LOCK_KEY = 815_001L;

    private final AuditLogJpaRepository rows;
    private final AuditHashChain chain;

    @PersistenceContext
    private EntityManager entityManager;

    public AuditPersistenceAdapter(AuditLogJpaRepository rows, AuditHashChain chain) {
        this.rows = rows;
        this.chain = chain;
    }

    @Override
    @Transactional
    public AuditLog append(AuditLog unsealed) {
        lockChain();
        AuditLogJpaEntity head = rows.findTopByOrderByTimestampDesc().orElse(null);
        String previousHash = null;
        Instant timestamp = unsealed.timestamp();
        if (head != null) {
            previousHash = head.hash;
            if (!timestamp.isAfter(head.timestamp)) {
                timestamp = head.timestamp.plusNanos(1);
            }
        }
        AuditLog sealed = chain.seal(unsealed.withChainPosition(previousHash, timestamp));
        rows.save(entity(sealed));
        return sealed;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditLog> search(AuditSearchCriteria criteria, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "timestamp"));
        return rows.findAll(specification(criteria), pageable).getContent().stream().map(this::domain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long count(AuditSearchCriteria criteria) {
        return rows.count(specification(criteria));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditLog> findAllOrdered() {
        return rows.findAllByOrderByTimestampAsc().stream().map(this::domain).toList();
    }

    private void lockChain() {
        // Constant literal (not user input): serializes the single global chain.
        entityManager.createNativeQuery("SELECT pg_advisory_xact_lock(" + CHAIN_LOCK_KEY + ")").getSingleResult();
    }

    private static Specification<AuditLogJpaEntity> specification(AuditSearchCriteria criteria) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.userId() != null) {
                predicates.add(builder.equal(root.get("userId"), criteria.userId()));
            }
            if (criteria.tableName() != null) {
                predicates.add(builder.equal(root.get("tableName"), criteria.tableName()));
            }
            if (criteria.recordId() != null) {
                predicates.add(builder.equal(root.get("recordId"), criteria.recordId()));
            }
            if (criteria.action() != null) {
                predicates.add(builder.equal(root.get("action"), criteria.action()));
            }
            if (criteria.outcome() != null) {
                predicates.add(builder.equal(root.get("outcome"), criteria.outcome().name()));
            }
            if (criteria.from() != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.get("timestamp"), criteria.from()));
            }
            if (criteria.to() != null) {
                predicates.add(builder.lessThanOrEqualTo(root.get("timestamp"), criteria.to()));
            }
            return builder.and(predicates.toArray(new Predicate[0]));
        };
    }

    private AuditLogJpaEntity entity(AuditLog log) {
        AuditLogJpaEntity entity = new AuditLogJpaEntity();
        entity.id = log.id();
        entity.userId = log.userId();
        entity.timestamp = log.timestamp();
        entity.tableName = log.subject().tableName();
        entity.recordId = log.subject().recordId();
        entity.action = log.action();
        entity.outcome = log.outcome().name();
        entity.beforeValueJson = log.beforeValueJson();
        entity.afterValueJson = log.afterValueJson();
        entity.errorCode = log.errorCode();
        entity.errorMessage = log.errorMessage();
        entity.previousHash = log.previousHash();
        entity.hash = log.hash();
        return entity;
    }

    private AuditLog domain(AuditLogJpaEntity entity) {
        return new AuditLog(entity.id, entity.userId, entity.timestamp,
                new AuditSubject(entity.tableName, entity.recordId), entity.action,
                AuditOutcome.valueOf(entity.outcome), entity.beforeValueJson, entity.afterValueJson, entity.errorCode,
                entity.errorMessage, entity.previousHash, entity.hash);
    }
}
