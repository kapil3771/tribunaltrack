package com.tribunaltrack.compensation.infra.persistence;

import com.tribunaltrack.compensation.domain.model.MacadInstrument;
import com.tribunaltrack.compensation.domain.model.MacadInstrumentTerm;
import com.tribunaltrack.compensation.domain.repository.MacadInstrumentRepository;
import com.tribunaltrack.shared.vo.Money;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class MacadInstrumentPersistenceAdapter implements MacadInstrumentRepository {

    private final MacadInstrumentJpaRepository instruments;
    private final MacadInstrumentTermJpaRepository terms;

    public MacadInstrumentPersistenceAdapter(
            MacadInstrumentJpaRepository instruments, MacadInstrumentTermJpaRepository terms) {
        this.instruments = instruments;
        this.terms = terms;
    }

    @Override
    public MacadInstrument save(MacadInstrument instrument) {
        MacadInstrumentJpaEntity entity = new MacadInstrumentJpaEntity();
        entity.caseId = instrument.caseId();
        entity.awardId = instrument.awardId();
        entity.orderReference = instrument.orderReference();
        entity.instrument = instrument.instrument();
        entity.principalAmount = instrument.principalAmount().amount();
        entity.openedOn = instrument.openedOn();
        entity = instruments.save(entity);

        List<MacadInstrumentTerm> savedTerms = new ArrayList<>();
        for (MacadInstrumentTerm term : instrument.terms()) {
            MacadInstrumentTermJpaEntity termEntity = new MacadInstrumentTermJpaEntity();
            termEntity.instrumentId = entity.getId();
            termEntity.sequenceNo = term.sequenceNo();
            termEntity.dueDate = term.dueDate();
            termEntity.amount = term.amount().amount();
            termEntity.description = term.description();
            savedTerms.add(toDomain(terms.save(termEntity)));
        }
        return toDomain(entity, savedTerms);
    }

    @Override
    public Optional<MacadInstrument> findById(Long id) {
        return instruments.findById(id).map(entity -> toDomain(entity, loadTerms(entity.getId())));
    }

    @Override
    public List<MacadInstrument> findByAwardId(Long awardId) {
        return instruments.findByAwardIdOrderByIdAsc(awardId).stream()
                .map(entity -> toDomain(entity, loadTerms(entity.getId())))
                .toList();
    }

    private List<MacadInstrumentTerm> loadTerms(Long instrumentId) {
        return terms.findByInstrumentIdOrderBySequenceNoAsc(instrumentId).stream()
                .map(this::toDomain)
                .toList();
    }

    private MacadInstrument toDomain(MacadInstrumentJpaEntity entity, List<MacadInstrumentTerm> terms) {
        return MacadInstrument.rehydrate(
                entity.getId(),
                entity.caseId,
                entity.awardId,
                entity.orderReference,
                entity.instrument,
                Money.inr(entity.principalAmount),
                entity.openedOn,
                entity.getCreatedBy(),
                entity.getCreatedAt(),
                terms);
    }

    private MacadInstrumentTerm toDomain(MacadInstrumentTermJpaEntity entity) {
        return new MacadInstrumentTerm(
                entity.getId(),
                entity.instrumentId,
                entity.sequenceNo,
                entity.dueDate,
                Money.inr(entity.amount),
                entity.description);
    }
}
