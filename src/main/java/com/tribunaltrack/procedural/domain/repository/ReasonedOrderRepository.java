package com.tribunaltrack.procedural.domain.repository;

import com.tribunaltrack.procedural.domain.model.ReasonedOrder;
import java.util.List;
import java.util.Optional;

public interface ReasonedOrderRepository {

    ReasonedOrder save(ReasonedOrder order);

    Optional<ReasonedOrder> findById(Long id);

    List<ReasonedOrder> findByCaseId(Long caseId);
}
