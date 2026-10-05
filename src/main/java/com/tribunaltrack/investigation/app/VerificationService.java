package com.tribunaltrack.investigation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.investigation.app.InvestigationCommands.VerificationDetails;
import com.tribunaltrack.investigation.domain.model.VerificationReport;
import com.tribunaltrack.investigation.domain.repository.InvestigationRepositories.VerificationReportRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VerificationService {
    private final CaseAccessService caseAccess; private final VehicleRepository vehicles; private final VerificationReportRepository repository;
    public VerificationService(CaseAccessService caseAccess, VehicleRepository vehicles, VerificationReportRepository repository) { this.caseAccess=caseAccess; this.vehicles=vehicles; this.repository=repository; }
    @Transactional public VerificationReport create(Long caseId, VerificationDetails d) {
        InvestigationGuard.requireCase(caseAccess, caseId); if (d.vehicleId()!=null) InvestigationGuard.requireVehicle(vehicles, d.vehicleId(), caseId);
        InvestigationGuard.requireConditional(d.licenceSuspendedCancelled(), d.licenceSuspensionDetails(), "Licence suspension details are required");
        InvestigationGuard.requireConditional(d.driverInjured(), d.driverInjuryDetails(), "Driver injury details are required");
        InvestigationGuard.requireConditional(d.driverUnderInfluence(), d.influenceDetails(), "Scientific report details are required");
        InvestigationGuard.requireConditional(d.driverPreviouslyInvolved(), d.priorCaseDetails(), "Prior FIR/MACT details are required");
        return repository.save(VerificationReport.record(caseId, d.vehicleId(), d.licenceVerified(), d.licenceVerificationRemarks(), d.licenceSuspendedCancelled(), d.licenceSuspensionDetails(), d.driverInjured(), d.driverInjuryDetails(), d.vehicleDrivenBy(), d.driverUnderInfluence(), d.influenceDetails(), d.driverCarryingMobile(), d.driverMobileNo(), d.driverMobileImei(), d.driverMobileMakeModel(), d.driverPreviouslyInvolved(), d.priorCaseStatus(), d.priorCaseDetails(), d.permitFitnessVerified(), d.permitFitnessRemarks(), d.ownerReportedToInsurer(), d.ownerReportedDate(), d.ownerProducedFledDriver(), d.injuryNature(), d.injuryDetails()));
    }
    @Transactional(readOnly=true) public List<VerificationReport> list(Long caseId) { InvestigationGuard.requireCase(caseAccess, caseId); return repository.findVerificationByCaseId(caseId); }
}
