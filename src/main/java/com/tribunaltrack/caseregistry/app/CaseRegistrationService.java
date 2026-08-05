package com.tribunaltrack.caseregistry.app;

import com.tribunaltrack.caseregistry.app.CaseCommands.AmendCase;
import com.tribunaltrack.caseregistry.app.CaseCommands.RegisterCase;
import com.tribunaltrack.caseregistry.domain.event.CaseRegisteredEvent;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Case registration and amendment (Blueprint §6 Case Registry
 * {@code CaseRegistrationService}). Enforces FIR natural-key uniqueness on
 * registration, drives the {@link Case} aggregate's factories/transitions, and
 * publishes {@link CaseRegisteredEvent} for audit. No business logic in
 * controllers — it lives here and on the aggregate.
 */
@Service
public class CaseRegistrationService {

    private final CaseRepository caseRepository;
    private final ApplicationEventPublisher events;

    public CaseRegistrationService(
            CaseRepository caseRepository, ApplicationEventPublisher events) {
        this.caseRepository = caseRepository;
        this.events = events;
    }

    /** Registers a new case, rejecting a duplicate FIR natural key. */
    @Transactional
    public Case register(RegisterCase command) {
        FirIdentifier fir = FirIdentifier.of(
                command.firNumber(), command.firDate(), command.policeStation(), command.section());
        if (caseRepository.existsByFir(fir)) {
            throw new ValidationException(
                    "A case already exists for FIR " + fir.firNumber()
                            + " at " + fir.policeStation());
        }
        Case registered = Case.register(
                fir,
                command.accidentDate(),
                command.accidentTime(),
                command.accidentPlace(),
                command.natureOfAccident());
        Case saved = caseRepository.save(registered);
        events.publishEvent(new CaseRegisteredEvent(
                saved.id(), saved.fir().firNumber(), saved.fir().policeStation()));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Case> listCases() {
        return caseRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Case getCase(Long id) {
        return caseRepository
                .findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Case", id));
    }

    /** Amends the mutable accident particulars and statutory section of a case. */
    @Transactional
    public Case amend(Long id, AmendCase command) {
        Case caseEntity = getCase(id);
        caseEntity.amendAccidentParticulars(
                command.accidentDate(),
                command.accidentTime(),
                command.accidentPlace(),
                command.natureOfAccident());
        if (command.section() != null) {
            caseEntity.amendFirSection(command.section());
        }
        return caseRepository.save(caseEntity);
    }

    /** Changes the registration status of a case (e.g. DRAFT → REGISTERED). */
    @Transactional
    public Case changeStatus(Long id, CaseStatus status) {
        Case caseEntity = getCase(id);
        caseEntity.changeStatus(status);
        return caseRepository.save(caseEntity);
    }
}
