package com.tribunaltrack.procedural.infra.persistence;

import com.tribunaltrack.procedural.domain.model.Hearing;
import com.tribunaltrack.procedural.domain.repository.HearingRepository;
import com.tribunaltrack.procedural.domain.vo.HearingPurpose;
import com.tribunaltrack.procedural.domain.vo.HearingStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class HearingPersistenceAdapter implements HearingRepository {

    private final HearingJpaRepository jpa;

    public HearingPersistenceAdapter(HearingJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Hearing save(Hearing hearing) {
        HearingJpaEntity entity = hearing.id() == null
                ? new HearingJpaEntity() : jpa.findById(hearing.id()).orElseThrow();
        entity.caseId = hearing.caseId();
        entity.purpose = hearing.purpose().name();
        entity.status = hearing.status().name();
        entity.scheduledDate = hearing.scheduledDate();
        entity.scheduledTime = hearing.scheduledTime();
        entity.location = hearing.location();
        entity.outcomeNotes = hearing.outcomeNotes();
        entity.heldOn = hearing.heldOn();
        entity.adjournmentReason = hearing.adjournmentReason();
        entity.nextHearingDate = hearing.nextHearingDate();
        entity.recordedBy = hearing.recordedBy();
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<Hearing> findById(Long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<Hearing> findByCaseId(Long caseId) {
        return jpa.findByCaseIdOrderByScheduledDateAscIdAsc(caseId).stream().map(this::toDomain).toList();
    }

    private Hearing toDomain(HearingJpaEntity entity) {
        return Hearing.rehydrate(
                entity.getId(), entity.caseId, HearingPurpose.valueOf(entity.purpose),
                HearingStatus.valueOf(entity.status), entity.scheduledDate, entity.scheduledTime,
                entity.location, entity.outcomeNotes, entity.heldOn, entity.adjournmentReason,
                entity.nextHearingDate, entity.recordedBy, null, entity.getCreatedAt());
    }
}
