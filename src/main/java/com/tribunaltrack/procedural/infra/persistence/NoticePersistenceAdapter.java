package com.tribunaltrack.procedural.infra.persistence;

import com.tribunaltrack.procedural.domain.model.Notice;
import com.tribunaltrack.procedural.domain.repository.NoticeRepository;
import com.tribunaltrack.procedural.domain.vo.NoticeStatus;
import com.tribunaltrack.procedural.domain.vo.NoticeType;
import com.tribunaltrack.procedural.domain.vo.ServiceMethod;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class NoticePersistenceAdapter implements NoticeRepository {

    private final NoticeJpaRepository jpa;

    public NoticePersistenceAdapter(NoticeJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Notice save(Notice notice) {
        NoticeJpaEntity entity = notice.id() == null
                ? new NoticeJpaEntity() : jpa.findById(notice.id()).orElseThrow();
        entity.caseId = notice.caseId();
        entity.hearingId = notice.hearingId();
        entity.orderId = notice.orderId();
        entity.noticeType = notice.noticeType().name();
        entity.addressee = notice.addressee();
        entity.serviceMethod = notice.serviceMethod().name();
        entity.status = notice.status().name();
        entity.issuedDate = notice.issuedDate();
        entity.servedDate = notice.servedDate();
        entity.acknowledgementDate = notice.acknowledgementDate();
        entity.proofReference = notice.proofReference();
        entity.acknowledgementReference = notice.acknowledgementReference();
        entity.failureReason = notice.failureReason();
        entity.remarks = notice.remarks();
        entity.recordedBy = notice.recordedBy();
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<Notice> findById(Long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<Notice> findByCaseId(Long caseId) {
        return jpa.findByCaseIdOrderByIdAsc(caseId).stream().map(this::toDomain).toList();
    }

    private Notice toDomain(NoticeJpaEntity entity) {
        return Notice.rehydrate(
                entity.getId(), entity.caseId, entity.hearingId, entity.orderId,
                NoticeType.valueOf(entity.noticeType), entity.addressee,
                ServiceMethod.valueOf(entity.serviceMethod), NoticeStatus.valueOf(entity.status),
                entity.issuedDate, entity.servedDate, entity.acknowledgementDate, entity.proofReference,
                entity.acknowledgementReference, entity.failureReason, entity.remarks,
                entity.recordedBy, null, entity.getCreatedAt());
    }
}
