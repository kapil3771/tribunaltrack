package com.tribunaltrack.procedural.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when a reasoned order is recorded. */
public final class OrderRecordedEvent extends DomainEvent {

    private final Long orderId;
    private final Long caseId;
    private final String orderType;

    public OrderRecordedEvent(Long orderId, Long caseId, String orderType) {
        this.orderId = orderId;
        this.caseId = caseId;
        this.orderType = orderType;
    }

    public Long orderId() {
        return orderId;
    }

    public Long caseId() {
        return caseId;
    }

    public String orderType() {
        return orderType;
    }
}
