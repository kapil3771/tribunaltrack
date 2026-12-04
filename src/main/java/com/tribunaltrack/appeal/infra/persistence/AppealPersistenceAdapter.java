package com.tribunaltrack.appeal.infra.persistence;

import com.tribunaltrack.appeal.domain.model.Appeal;
import com.tribunaltrack.appeal.domain.repository.AppealRepository;
import com.tribunaltrack.appeal.domain.vo.AppealStatus;
import com.tribunaltrack.appeal.domain.vo.AppellateForum;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class AppealPersistenceAdapter implements AppealRepository {

    private final AppealJpaRepository jpa;

    public AppealPersistenceAdapter(AppealJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Appeal save(Appeal appeal) {
        AppealJpaEntity entity = appeal.id() == null
                ? new AppealJpaEntity() : jpa.findById(appeal.id()).orElseThrow();
        entity.caseId = appeal.caseId();
        entity.awardId = appeal.awardId();
        entity.forum = appeal.forum().name();
        entity.appealNumber = appeal.appealNumber();
        entity.filedOn = appeal.filedOn();
        entity.appellant = appeal.appellant();
        entity.respondent = appeal.respondent();
        entity.status = appeal.status().name();
        entity.stayGrantedOn = appeal.stayGrantedOn();
        entity.stayLiftedOn = appeal.stayLiftedOn();
        entity.stayOrderReference = appeal.stayOrderReference();
        entity.stayModificationNote = appeal.stayModificationNote();
        entity.disposalDate = appeal.disposalDate();
        entity.disposalOutcome = appeal.disposalOutcome();
        entity.remandOrderReference = appeal.remandOrderReference();
        entity.recordedBy = appeal.recordedBy();
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<Appeal> findById(Long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<Appeal> findByCaseId(Long caseId) {
        return jpa.findByCaseIdOrderByIdAsc(caseId).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<Appeal> findActiveStay(Long caseId) {
        return jpa.findFirstByCaseIdAndStayGrantedOnIsNotNullAndStayLiftedOnIsNullOrderByIdDesc(caseId)
                .filter(entity -> AppealStatus.valueOf(entity.status) != AppealStatus.DISPOSED
                        && AppealStatus.valueOf(entity.status) != AppealStatus.REMANDED
                        && AppealStatus.valueOf(entity.status) != AppealStatus.WITHDRAWN)
                .map(this::toDomain);
    }

    private Appeal toDomain(AppealJpaEntity entity) {
        return Appeal.rehydrate(
                entity.getId(), entity.caseId, entity.awardId, AppellateForum.valueOf(entity.forum),
                entity.appealNumber, entity.filedOn, entity.appellant, entity.respondent,
                AppealStatus.valueOf(entity.status), entity.stayGrantedOn, entity.stayLiftedOn,
                entity.stayOrderReference, entity.stayModificationNote, entity.disposalDate,
                entity.disposalOutcome, entity.remandOrderReference, entity.recordedBy, null,
                entity.getCreatedAt());
    }
}
