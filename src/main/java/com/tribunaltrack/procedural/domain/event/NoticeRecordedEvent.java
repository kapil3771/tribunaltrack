package com.tribunaltrack.procedural.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when a notice record is created. Carries identifiers only. */
public final class NoticeRecordedEvent extends DomainEvent {

    private final Long noticeId;
    private final Long caseId;

    public NoticeRecordedEvent(Long noticeId, Long caseId) {
        this.noticeId = noticeId;
        this.caseId = caseId;
    }

    public Long noticeId() {
        return noticeId;
    }

    public Long caseId() {
        return caseId;
    }
}
