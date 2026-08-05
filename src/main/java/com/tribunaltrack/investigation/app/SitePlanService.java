package com.tribunaltrack.investigation.app;

import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.investigation.app.InvestigationCommands.SitePlanDetails;
import com.tribunaltrack.investigation.domain.model.SitePlan;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.SitePlanRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SitePlanService {
    private final CaseRepository cases; private final SitePlanRepository repository;
    public SitePlanService(CaseRepository cases, SitePlanRepository repository) { this.cases = cases; this.repository = repository; }
    @Transactional public SitePlan save(Long caseId, SitePlanDetails d) {
        InvestigationGuard.requireCase(cases, caseId); Long id = repository.findSitePlanByCaseId(caseId).map(SitePlan::id).orElse(null);
        return repository.save(new SitePlan(id, caseId, d.preparationDate(), d.collisionFromType(), d.roadDirection(), d.numberOfLanes(), d.roadWidth(), d.areaType(), d.roadOwningAgency(), d.structureType(), d.roadSurfaceType(), d.surfaceCondition(), d.carriagewayType(), d.accidentLocation(), d.horizontalCurve(), d.verticalCurve(), d.junctionType(), d.junctionControl(), d.sightDistance(), d.speedLimit(), d.roadMargins(), d.terrainType(), d.surfaceGradientType(), d.physicalDividerBarrier(), d.medianType(), d.pedestrianInfrastructure(), d.ongoingRoadWork(), d.roadMarkings(), d.roadSignBoard(), d.roadAccidentFactors(), d.detailedSitePlan()));
    }
    @Transactional(readOnly=true) public SitePlan get(Long caseId) { InvestigationGuard.requireCase(cases, caseId); return repository.findSitePlanByCaseId(caseId).orElseThrow(() -> ResourceNotFoundException.of("SitePlan", caseId)); }
}
