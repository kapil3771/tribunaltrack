package com.tribunaltrack.postaward.api.dto;

import com.tribunaltrack.postaward.domain.model.PostAwardObligation;

public record ObligationResponse(
        Long id,
        Long caseId,
        Long awardId,
        String category,
        int annexureClause,
        String responsibleParty,
        boolean tribunalControlled,
        String recipient,
        String dueDate,
        String dueDateSource,
        String status,
        String submittedAt,
        String completedAt,
        String evidenceReference,
        String outcome,
        String cancellationReason) {

    public static ObligationResponse from(PostAwardObligation obligation) {
        return new ObligationResponse(
                obligation.id(),
                obligation.caseId(),
                obligation.awardId(),
                obligation.category().name(),
                obligation.category().annexureClause(),
                obligation.responsibleParty().name(),
                obligation.tribunalControlled(),
                obligation.recipient(),
                obligation.dueDate() == null ? null : obligation.dueDate().toString(),
                obligation.dueDateSource(),
                obligation.status().name(),
                obligation.submittedAt() == null ? null : obligation.submittedAt().toString(),
                obligation.completedAt() == null ? null : obligation.completedAt().toString(),
                obligation.evidenceReference(),
                obligation.outcome(),
                obligation.cancellationReason());
    }
}
