package com.tribunaltrack.compensation.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface MacadPaymentJpaRepository extends JpaRepository<MacadPaymentJpaEntity, Long> {

    List<MacadPaymentJpaEntity> findByInstrumentIdOrderByIdAsc(Long instrumentId);

    boolean existsByInstrumentIdAndBankReference(Long instrumentId, String bankReference);
}

interface MacadSettlementJpaRepository extends JpaRepository<MacadSettlementJpaEntity, Long> {

    Optional<MacadSettlementJpaEntity> findByInstrumentId(Long instrumentId);
}
