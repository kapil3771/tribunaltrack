package com.tribunaltrack.procedural.domain.repository;

import com.tribunaltrack.procedural.domain.model.ExaminationRecord;
import java.util.List;
import java.util.Optional;

public interface ExaminationRecordRepository {

    ExaminationRecord save(ExaminationRecord examination);

    Optional<ExaminationRecord> findById(Long id);

    List<ExaminationRecord> findByCaseId(Long caseId);
}
