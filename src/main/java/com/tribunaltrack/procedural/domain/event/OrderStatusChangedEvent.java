package com.tribunaltrack.procedural.domain.event;

import com.tribunaltrack.shared.event.DomainEvent;

/** Published when an order is pronounced or a certified copy is issued. */
public final class OrderStatusChangedEvent extends DomainEvent {

    private final Long orderId;
    private final Long caseId;
    private final String transition;
    private final String status;

    public OrderStatusChangedEvent(Long orderId, Long caseId, String transition, String status) {
        this.orderId = orderId;
        this.caseId = caseId;
        this.transition = transition;
        this.status = status;
    }

    public Long orderId() {
        return orderId;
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
