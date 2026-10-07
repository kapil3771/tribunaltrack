package com.tribunaltrack.compensation.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface DisbursementPaymentJpaRepository extends JpaRepository<DisbursementPaymentJpaEntity, Long> {

    List<DisbursementPaymentJpaEntity> findByAwardIdOrderByIdAsc(Long awardId);

    boolean existsByAwardIdAndPaymentReference(Long awardId, String paymentReference);
}
