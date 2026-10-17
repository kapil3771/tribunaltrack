package com.tribunaltrack.caseregistry.infra.persistence.mapper;

import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.caseregistry.infra.persistence.CaseParticipantJpaEntity;

/** Maps between {@link CaseParticipant} and its JPA row. */
public final class CaseParticipantPersistenceMapper {

    private CaseParticipantPersistenceMapper() {
    }

    public static CaseParticipant toDomain(CaseParticipantJpaEntity entity) {
        return CaseParticipant.rehydrate(
                entity.getId(),
                entity.getCaseId(),
                entity.getUserId(),
                ParticipantRole.from(entity.getParticipantRole()),
                entity.getInsurancePolicyId(),
                entity.getPersonId(),
                entity.getVerificationStatus() == null
                        ? VerificationStatus.UNVERIFIED
                        : VerificationStatus.valueOf(entity.getVerificationStatus()),
                entity.getAssignedBy(),
                entity.getAssignedAt(),
                entity.getRevokedAt());
    }

    public static CaseParticipantJpaEntity toNewEntity(CaseParticipant participant) {
        CaseParticipantJpaEntity entity = new CaseParticipantJpaEntity();
        applyToEntity(participant, entity);
        return entity;
    }

    /** Copies mutable state (revocation) onto an already-managed entity. */
    public static void applyToEntity(CaseParticipant participant, CaseParticipantJpaEntity entity) {
        entity.setCaseId(participant.caseId());
        entity.setUserId(participant.userId());
        entity.setParticipantRole(participant.role().name());
        entity.setInsurancePolicyId(participant.insurancePolicyId());
        entity.setPersonId(participant.personId());
        entity.setVerificationStatus(participant.verificationStatus().name());
        entity.setAssignedBy(participant.assignedBy());
        entity.setAssignedAt(participant.assignedAt());
        entity.setRevokedAt(participant.revokedAt());
    }
}
