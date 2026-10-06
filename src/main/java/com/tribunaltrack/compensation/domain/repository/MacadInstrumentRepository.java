package com.tribunaltrack.compensation.domain.repository;

import com.tribunaltrack.compensation.domain.model.MacadInstrument;
import java.util.List;
import java.util.Optional;

/** Persistence port for MACAD instrument and schedule records (Decision C). */
public interface MacadInstrumentRepository {

    MacadInstrument save(MacadInstrument instrument);

    Optional<MacadInstrument> findById(Long id);

    List<MacadInstrument> findByAwardId(Long awardId);
}
