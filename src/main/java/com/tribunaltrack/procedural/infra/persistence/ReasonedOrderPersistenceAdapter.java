package com.tribunaltrack.procedural.infra.persistence;

import com.tribunaltrack.procedural.domain.model.ReasonedOrder;
import com.tribunaltrack.procedural.domain.repository.ReasonedOrderRepository;
import com.tribunaltrack.procedural.domain.vo.OrderStatus;
import com.tribunaltrack.procedural.domain.vo.OrderType;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class ReasonedOrderPersistenceAdapter implements ReasonedOrderRepository {

    private final ReasonedOrderJpaRepository jpa;

    public ReasonedOrderPersistenceAdapter(ReasonedOrderJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public ReasonedOrder save(ReasonedOrder order) {
        ReasonedOrderJpaEntity entity = order.id() == null
                ? new ReasonedOrderJpaEntity() : jpa.findById(order.id()).orElseThrow();
        entity.caseId = order.caseId();
        entity.hearingId = order.hearingId();
        entity.orderType = order.orderType().name();
        entity.orderNumber = order.orderNumber();
        entity.title = order.title();
        entity.orderDate = order.orderDate();
        entity.pronouncedDate = order.pronouncedDate();
        entity.pronouncedBy = order.pronouncedBy();
        entity.reasonedText = order.reasonedText();
        entity.status = order.status().name();
        entity.certifiedCopyDocumentId = order.certifiedCopyDocumentId();
        entity.recordedBy = order.recordedBy();
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<ReasonedOrder> findById(Long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<ReasonedOrder> findByCaseId(Long caseId) {
        return jpa.findByCaseIdOrderByOrderDateAscIdAsc(caseId).stream().map(this::toDomain).toList();
    }

    private ReasonedOrder toDomain(ReasonedOrderJpaEntity entity) {
        return ReasonedOrder.rehydrate(
                entity.getId(), entity.caseId, entity.hearingId, OrderType.valueOf(entity.orderType),
                entity.orderNumber, entity.title, entity.orderDate, entity.reasonedText,
                OrderStatus.valueOf(entity.status), entity.pronouncedDate, entity.pronouncedBy,
                entity.certifiedCopyDocumentId, entity.recordedBy, null, entity.getCreatedAt());
    }
}
