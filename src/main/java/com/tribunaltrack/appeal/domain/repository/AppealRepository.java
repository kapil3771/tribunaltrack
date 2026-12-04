package com.tribunaltrack.appeal.domain.repository;

import com.tribunaltrack.appeal.domain.model.Appeal;
import java.util.List;
import java.util.Optional;

public interface AppealRepository {

    Appeal save(Appeal appeal);

    Optional<Appeal> findById(Long id);

    List<Appeal> findByCaseId(Long caseId);

    /** The appeal whose stay is currently in force on the case, if any. */
    Optional<Appeal> findActiveStay(Long caseId);
}
