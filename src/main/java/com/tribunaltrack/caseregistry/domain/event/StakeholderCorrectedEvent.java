package com.tribunaltrack.caseregistry.domain.event;

public record StakeholderCorrectedEvent(Long personId, Long caseId, Long actorUserId,
                                       String encryptedBefore, String encryptedAfter) {}
