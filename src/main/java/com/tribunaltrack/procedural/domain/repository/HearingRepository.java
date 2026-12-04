package com.tribunaltrack.procedural.domain.repository;

import com.tribunaltrack.procedural.domain.model.Hearing;
import java.util.List;
import java.util.Optional;

public interface HearingRepository {

    Hearing save(Hearing hearing);

    Optional<Hearing> findById(Long id);

    List<Hearing> findByCaseId(Long caseId);
}
