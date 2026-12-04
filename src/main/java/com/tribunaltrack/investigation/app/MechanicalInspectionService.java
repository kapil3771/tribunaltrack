package com.tribunaltrack.investigation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.investigation.app.InvestigationCommands.MechanicalDetails;
import com.tribunaltrack.investigation.domain.model.MechanicalInspection;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.MechanicalInspectionRepository;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MechanicalInspectionService {
    private final CaseAccessService caseAccess; private final VehicleRepository vehicles; private final MechanicalInspectionRepository repository;
    public MechanicalInspectionService(CaseAccessService caseAccess, VehicleRepository vehicles, MechanicalInspectionRepository repository) { this.caseAccess=caseAccess; this.vehicles=vehicles; this.repository=repository; }
    @Transactional public MechanicalInspection create(Long caseId, MechanicalDetails d) {
        caseAccess.requireCaseForUpdate(caseId); InvestigationGuard.requireVehicle(vehicles, d.vehicleId(), caseId);
        InvestigationGuard.requireConditional(d.paintTransferFound(), d.paintTransferLocation(), "Paint-transfer location is required when paint transfer is found");
        InvestigationGuard.requireJson(d.findingsJson(), "findingsJson");
        if (repository.findMechanicalByCaseId(caseId).stream().anyMatch(i -> i.vehicleId().equals(d.vehicleId())))
            throw new ValidationException("An inspection is already recorded for this vehicle. The original record is preserved; upload a revised signed report in Documents.",
                    Map.of("vehicleId", "One inspection record per vehicle is supported"));
        return repository.save(MechanicalInspection.record(caseId, d.vehicleId(), d.inspectionDate(), d.inspectorName(), d.inspectorRegistrationNo(), d.signatureDate(), d.inspectionLocation(), d.paintTransferFound(), d.paintTransferColour(), d.paintTransferLocation(), d.scratchType(), d.scratchLocation(), d.pointOfImpact(), d.steeringCondition(), d.wheelsCondition(), d.damageDescription(), d.findingsJson()));
    }
    @Transactional(readOnly=true) public List<MechanicalInspection> list(Long caseId) { InvestigationGuard.requireCase(caseAccess, caseId); return repository.findMechanicalByCaseId(caseId); }
}
