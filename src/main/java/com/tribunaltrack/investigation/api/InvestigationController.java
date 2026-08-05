package com.tribunaltrack.investigation.api;

import com.tribunaltrack.investigation.app.*;
import com.tribunaltrack.investigation.app.InvestigationCommands.*;
import com.tribunaltrack.investigation.domain.model.*;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Investigation capture API defined by Blueprint §7. */
@RestController
@RequestMapping("/api/v1")
public class InvestigationController {
    private final AccidentDetailService accidents; private final SitePlanService sitePlans;
    private final MechanicalInspectionService inspections; private final TreatmentService treatments;
    private final VerificationService verifications;
    public InvestigationController(AccidentDetailService accidents, SitePlanService sitePlans,
            MechanicalInspectionService inspections, TreatmentService treatments,
            VerificationService verifications) { this.accidents=accidents; this.sitePlans=sitePlans; this.inspections=inspections; this.treatments=treatments; this.verifications=verifications; }

    @GetMapping("/cases/{caseId}/accident-details") @PreAuthorize("hasAuthority('INVESTIGATION_READ')")
    public AccidentDetail getAccident(@PathVariable Long caseId) { return accidents.get(caseId); }
    @PutMapping("/cases/{caseId}/accident-details") @PreAuthorize("hasAuthority('INVESTIGATION_WRITE')")
    public AccidentDetail saveAccident(@PathVariable Long caseId, @Valid @RequestBody AccidentDetails request) { return accidents.save(caseId, request); }

    @GetMapping("/cases/{caseId}/site-plan") @PreAuthorize("hasAuthority('INVESTIGATION_READ')")
    public SitePlan getSitePlan(@PathVariable Long caseId) { return sitePlans.get(caseId); }
    @PutMapping("/cases/{caseId}/site-plan") @PreAuthorize("hasAuthority('INVESTIGATION_WRITE')")
    public SitePlan saveSitePlan(@PathVariable Long caseId, @Valid @RequestBody SitePlanDetails request) { return sitePlans.save(caseId, request); }

    @GetMapping("/cases/{caseId}/mechanical-inspections") @PreAuthorize("hasAuthority('INVESTIGATION_READ')")
    public List<MechanicalInspection> listInspections(@PathVariable Long caseId) { return inspections.list(caseId); }
    @PostMapping("/cases/{caseId}/mechanical-inspections") @PreAuthorize("hasAuthority('INVESTIGATION_WRITE')")
    public ResponseEntity<MechanicalInspection> createInspection(@PathVariable Long caseId, @Valid @RequestBody MechanicalDetails request) {
        var created=inspections.create(caseId,request); return ResponseEntity.created(URI.create("/api/v1/cases/"+caseId+"/mechanical-inspections/"+created.id())).body(created);
    }

    @GetMapping("/hospitals") @PreAuthorize("hasAuthority('INVESTIGATION_READ')")
    public List<Hospital> listHospitals() { return treatments.listHospitals(); }
    @PostMapping("/hospitals") @PreAuthorize("hasAuthority('INVESTIGATION_WRITE')")
    public ResponseEntity<Hospital> createHospital(@Valid @RequestBody HospitalDetails request) { var created=treatments.createHospital(request); return ResponseEntity.created(URI.create("/api/v1/hospitals/"+created.id())).body(created); }

    @GetMapping("/cases/{caseId}/treatments") @PreAuthorize("hasAuthority('INVESTIGATION_READ')")
    public List<TreatmentRecord> listTreatments(@PathVariable Long caseId) { return treatments.list(caseId); }
    @PostMapping("/cases/{caseId}/treatments") @PreAuthorize("hasAuthority('INVESTIGATION_WRITE')")
    public ResponseEntity<TreatmentRecord> createTreatment(@PathVariable Long caseId, @Valid @RequestBody TreatmentDetails request) { var created=treatments.create(caseId,request); return ResponseEntity.created(URI.create("/api/v1/cases/"+caseId+"/treatments/"+created.id())).body(created); }

    @GetMapping("/cases/{caseId}/verifications") @PreAuthorize("hasAuthority('INVESTIGATION_READ')")
    public List<VerificationReport> listVerifications(@PathVariable Long caseId) { return verifications.list(caseId); }
    @PostMapping("/cases/{caseId}/verifications") @PreAuthorize("hasAuthority('INVESTIGATION_VERIFY')")
    public ResponseEntity<VerificationReport> createVerification(@PathVariable Long caseId, @Valid @RequestBody VerificationDetails request) { var created=verifications.create(caseId,request); return ResponseEntity.created(URI.create("/api/v1/cases/"+caseId+"/verifications/"+created.id())).body(created); }
}
