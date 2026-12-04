package com.tribunaltrack.procedural.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when a notice changes lifecycle state (ISSUED/SERVED/…). */
public final class NoticeStatusChangedEvent extends DomainEvent {

    private final Long noticeId;
    private final Long caseId;
    private final String transition;
    private final String status;

    public NoticeStatusChangedEvent(Long noticeId, Long caseId, String transition, String status) {
        this.noticeId = noticeId;
        this.caseId = caseId;
        this.transition = transition;
        this.status = status;
    }

    public Long noticeId() {
        return noticeId;
    }

    public Long caseId() {
        return caseId;
    }

    public String transition() {
        return transition;
    }

    public String status() {
        return status;
    }
}
