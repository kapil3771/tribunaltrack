package com.tribunaltrack.compensation.domain.repository;

import com.tribunaltrack.compensation.domain.model.DisbursementPayment;
import java.util.List;
import java.util.Optional;

public interface DisbursementPaymentRepository {

    DisbursementPayment save(DisbursementPayment payment);

    Optional<DisbursementPayment> findById(Long id);

    List<DisbursementPayment> findByAwardId(Long awardId);

    boolean existsByAwardIdAndPaymentReference(Long awardId, String paymentReference);
}
