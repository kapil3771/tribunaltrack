package com.tribunaltrack.investigation.app;

import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.investigation.app.InvestigationCommands.MechanicalDetails;
import com.tribunaltrack.investigation.domain.model.MechanicalInspection;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.MechanicalInspectionRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MechanicalInspectionService {
    private final CaseRepository cases; private final VehicleRepository vehicles; private final MechanicalInspectionRepository repository;
    public MechanicalInspectionService(CaseRepository cases, VehicleRepository vehicles, MechanicalInspectionRepository repository) { this.cases=cases; this.vehicles=vehicles; this.repository=repository; }
    @Transactional public MechanicalInspection create(Long caseId, MechanicalDetails d) {
        InvestigationGuard.requireCase(cases, caseId); InvestigationGuard.requireVehicle(vehicles, d.vehicleId(), caseId);
        InvestigationGuard.requireConditional(d.paintTransferFound(), d.paintTransferLocation(), "Paint-transfer location is required when paint transfer is found");
        return repository.save(MechanicalInspection.record(caseId, d.vehicleId(), d.inspectionDate(), d.inspectorName(), d.inspectorRegistrationNo(), d.signatureDate(), d.inspectionLocation(), d.paintTransferFound(), d.paintTransferColour(), d.paintTransferLocation(), d.scratchType(), d.scratchLocation(), d.pointOfImpact(), d.steeringCondition(), d.wheelsCondition(), d.damageDescription(), d.findingsJson()));
    }
    @Transactional(readOnly=true) public List<MechanicalInspection> list(Long caseId) { InvestigationGuard.requireCase(cases, caseId); return repository.findMechanicalByCaseId(caseId); }
}
