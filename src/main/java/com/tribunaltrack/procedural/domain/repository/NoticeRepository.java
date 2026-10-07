package com.tribunaltrack.procedural.domain.repository;

import com.tribunaltrack.procedural.domain.model.Notice;
import java.util.List;
import java.util.Optional;

public interface NoticeRepository {

    Notice save(Notice notice);

    Optional<Notice> findById(Long id);

    List<Notice> findByCaseId(Long caseId);
}
