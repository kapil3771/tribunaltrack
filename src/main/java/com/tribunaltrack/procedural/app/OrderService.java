package com.tribunaltrack.procedural.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.procedural.domain.event.OrderRecordedEvent;
import com.tribunaltrack.procedural.domain.event.OrderStatusChangedEvent;
import com.tribunaltrack.procedural.domain.model.ReasonedOrder;
import com.tribunaltrack.procedural.domain.repository.ReasonedOrderRepository;
import com.tribunaltrack.procedural.domain.vo.OrderType;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reasoned-order registry (PROC-004). */
@Service
public class OrderService {

    private final ReasonedOrderRepository orders;
    private final ProceduralReferenceGuard references;
    private final CaseAccessService caseAccess;
    private final ApplicationEventPublisher events;

    public OrderService(
            ReasonedOrderRepository orders,
            ProceduralReferenceGuard references,
            CaseAccessService caseAccess,
            ApplicationEventPublisher events) {
        this.orders = orders;
        this.references = references;
        this.caseAccess = caseAccess;
        this.events = events;
    }

    @Transactional
    public ReasonedOrder draft(
            Long caseId, Long hearingId, OrderType orderType, String orderNumber, String title,
            LocalDate orderDate, String reasonedText, Long actor) {
        caseAccess.requireCase(caseId);
        references.requireHearing(caseId, hearingId);
        ReasonedOrder saved = orders.save(ReasonedOrder.draft(
                caseId, hearingId, orderType, orderNumber, title, orderDate, reasonedText, actor));
        events.publishEvent(new OrderRecordedEvent(saved.id(), saved.caseId(), saved.orderType().name()));
        return saved;
    }

    @Transactional(readOnly = true)
    public ReasonedOrder get(Long orderId) {
        ReasonedOrder order = require(orderId);
        caseAccess.requireCaseRead(order.caseId());
        return order;
    }

    @Transactional(readOnly = true)
    public List<ReasonedOrder> listByCase(Long caseId) {
        caseAccess.requireCaseRead(caseId);
        return orders.findByCaseId(caseId);
    }

    @Transactional
    public ReasonedOrder pronounce(Long orderId, LocalDate pronouncedDate, String pronouncedBy, Long actor) {
        return transition(orderId, "PRONOUNCED",
                order -> order.pronounce(pronouncedDate, pronouncedBy, actor));
    }

    @Transactional
    public ReasonedOrder attachCertifiedCopy(Long orderId, Long documentId, Long actor) {
        ReasonedOrder order = require(orderId);
        caseAccess.requireCase(order.caseId());
        references.requireDocument(order.caseId(), documentId);
        order.attachCertifiedCopy(documentId, actor);
        ReasonedOrder saved = orders.save(order);
        events.publishEvent(new OrderStatusChangedEvent(
                saved.id(), saved.caseId(), "CERTIFIED_COPY_ISSUED", saved.status().name()));
        return saved;
    }

    private ReasonedOrder transition(Long orderId, String transition, Consumer<ReasonedOrder> change) {
        ReasonedOrder order = require(orderId);
        caseAccess.requireCase(order.caseId());
        change.accept(order);
        ReasonedOrder saved = orders.save(order);
        events.publishEvent(new OrderStatusChangedEvent(
                saved.id(), saved.caseId(), transition, saved.status().name()));
        return saved;
    }

    private ReasonedOrder require(Long orderId) {
        return orders.findById(orderId)
                .orElseThrow(() -> ResourceNotFoundException.of("Order", orderId));
    }
}
