package com.tribunaltrack.procedural.domain.repository;

import com.tribunaltrack.procedural.domain.model.EvidenceRecord;
import java.util.List;
import java.util.Optional;

public interface EvidenceRecordRepository {

    EvidenceRecord save(EvidenceRecord evidence);

    Optional<EvidenceRecord> findById(Long id);

    List<EvidenceRecord> findByCaseId(Long caseId);
}
