package com.tribunaltrack.appeal.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when an appeal is filed. */
public final class AppealFiledEvent extends DomainEvent {

    private final Long appealId;
    private final Long caseId;
    private final String forum;

    public AppealFiledEvent(Long appealId, Long caseId, String forum) {
        this.appealId = appealId;
        this.caseId = caseId;
        this.forum = forum;
    }

    public Long appealId() {
        return appealId;
    }

    public Long caseId() {
        return caseId;
    }

    public String forum() {
        return forum;
    }
}
