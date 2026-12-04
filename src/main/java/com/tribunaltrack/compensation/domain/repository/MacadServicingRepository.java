package com.tribunaltrack.compensation.domain.repository;

import com.tribunaltrack.compensation.domain.model.MacadPayment;
import com.tribunaltrack.compensation.domain.model.MacadSettlement;
import java.util.List;
import java.util.Optional;

/** Persistence port for MACAD servicing records (MACAD-001/002/003). */
public interface MacadServicingRepository {

    MacadPayment savePayment(MacadPayment payment);

    Optional<MacadPayment> findPaymentById(Long id);

    List<MacadPayment> findPaymentsByInstrumentId(Long instrumentId);

    boolean existsPaymentByInstrumentIdAndBankReference(Long instrumentId, String bankReference);

    MacadSettlement saveSettlement(MacadSettlement settlement);

    Optional<MacadSettlement> findSettlementByInstrumentId(Long instrumentId);
}
