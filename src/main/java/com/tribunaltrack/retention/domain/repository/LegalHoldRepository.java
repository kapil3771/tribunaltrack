package com.tribunaltrack.retention.domain.repository;

import com.tribunaltrack.retention.domain.LegalHold;
import java.util.List;
import java.util.Optional;

public interface LegalHoldRepository {

    LegalHold save(LegalHold hold);

    Optional<LegalHold> findById(Long id);

    List<LegalHold> findBySubject(String subjectType, String subjectId);

    List<LegalHold> findAll();
}
