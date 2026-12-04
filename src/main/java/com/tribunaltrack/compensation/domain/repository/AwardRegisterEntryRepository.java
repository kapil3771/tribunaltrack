package com.tribunaltrack.compensation.domain.repository;
import com.tribunaltrack.compensation.domain.model.AwardRegisterEntry; import java.time.LocalDate; import java.util.List;
public interface AwardRegisterEntryRepository {AwardRegisterEntry save(AwardRegisterEntry entry);List<AwardRegisterEntry> findByEntryDateBetween(LocalDate from,LocalDate to);}
