package com.tribunaltrack.investigation.app;

import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.investigation.app.InvestigationCommands.AccidentDetails;
import com.tribunaltrack.investigation.domain.model.AccidentDetail;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.AccidentDetailRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccidentDetailService {
    private final CaseRepository cases; private final AccidentDetailRepository repository;
    public AccidentDetailService(CaseRepository cases, AccidentDetailRepository repository) { this.cases = cases; this.repository = repository; }
    @Transactional public AccidentDetail save(Long caseId, AccidentDetails d) {
        InvestigationGuard.requireCase(cases, caseId);
        Long id = repository.findAccidentByCaseId(caseId).map(AccidentDetail::id).orElse(null);
        return repository.save(new AccidentDetail(id, caseId, d.severity(), d.collisionType(), d.collisionNature(), d.initialObservation(), d.weatherCondition(), d.lightCondition(), d.accidentSpot(), d.visibility(), d.loadCondition1(), d.loadCondition2(), d.roadClassification(), d.localBody()));
    }
    @Transactional(readOnly=true) public AccidentDetail get(Long caseId) { InvestigationGuard.requireCase(cases, caseId); return repository.findAccidentByCaseId(caseId).orElseThrow(() -> ResourceNotFoundException.of("AccidentDetail", caseId)); }
}
